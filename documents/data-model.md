# The data model

UrbanMove is **stateless by default** (ADR-0003): only three services own a DynamoDB table, and only because
each must refuse a competing action at the instant it happens. Everything else is either in Amazon Cognito
(users, ADR-0004) or derived from events: the S3 data lake holds the complete history, and the data marts are
views of it that can always be rebuilt. This document says who owns each piece of data, what it holds and why. It describes and
creates nothing; each store is created next to who owns it:

| Data | Created in |
| --- | --- |
| Service tables | `applications/backend/services/<service>/infra/` |
| Data lake | `applications/backend/data-lake/infra/` |
| Data marts | `applications/backend/data-marts/`, when they are written |

## The starting point

In DynamoDB the model does not come from the entities: it comes from the **queries** and, here, from the
**races** each table must stop. Before fixing a key, the access patterns of each service are written down, and
the table is designed so that each one is a `GetItem` or a `Query`, never a `Scan`. The list of functions and
the data each one touches is in `applications/backend/functions.json` (field `uses`); the summary is in `applications/backend/README.md`.

## The three service tables

All three are DynamoDB on-demand, with point-in-time recovery and encryption. Each table's stream publishes its
events through EventBridge Pipes (a transactional outbox: if the write succeeds, the event goes out). Nobody
else reads or writes them.

**Outbox items** ([ADR-0006](adr/0006-outbox-event-carried-in-the-item.md)). A change that publishes writes
one extra item per event, in the same transaction as the change:

| Attribute | Value |
| --- | --- |
| the table's key (`vehicleId` or `orderId`) | `EVENT#<eventId>` |
| `outbox` | `{ detailType: "<event type>", detail: "<the {metadata, data} object as a JSON string>" }` |
| `ttl` | 7 days later, in epoch seconds, so DynamoDB deletes it |

The Pipe (`applications/infra-core/modules/outbox_pipe`) forwards only records that carry `outbox`, with source
`urbanmove.<table>`. Business items never carry `outbox`, and event items never carry `userId` or `status`, so the
indexes do not see them.

| Table | Owner | Key | What the item holds | Conditional writes |
| --- | --- | --- | --- | --- |
| `reservations` | reservations | `vehicleId` | reservationId, userId, status (pending, active, converted), expiresAt, rideId. GSI `by-user` on userId. | Reserve: only if no item exists for the vehicle. Confirm and convert: only if the reservationId matches and the status is the expected one. Release (cancel, expire, RideFinished): delete the item, only if the reservationId matches. |
| `maintenance-orders` | maintenance-orders | `orderId`, plus lock items `VEHICLE#<id>` | type, reason, status (open, in_progress, ready, completed, cancelled), assignedTo, notes, version. GSI `by-status` on status (sparse: lock items have none). | Open: one transaction writes the order and the vehicle lock, only if the lock does not exist. Update: only if the version matches (If-Match). Close: update the order and delete the lock in one transaction. |
| `relocation-orders` | relocation-orders | `orderId` | zones, vehicleIds, status, source, assignedCrew, version. GSI `by-status` on status: active orders are one `Query` per active status. | Accept, start, complete: only if the version matches (If-Match). |

Why no other service has a table (ADR-0003):

- **Availability** locks nothing; it reads the Fleet mart. Staff withdrawals are events.
- **Rides** derives `rideId` from `reservationId`, so a repeated start is the same ride and consumers keep the
  first RideFinished. Ride start time comes from the Rides mart.
- **Telemetry** judges each reading on its own, with the previous value and the open ride from fast marts.
  Readings go to Kinesis and Firehose (`raw/telemetry`), never to a table or the bus.
- **Acquisitions** derives `vehicleId` and `eventId` from the serial number, so retries are harmless.
- **Zones** publishes edits as events; the `zone-catalog` mart follows 1-2 seconds later.
- **Identity, Profiles, Notifications** keep credentials, personal data and push endpoints in Cognito.
- **Inventory, Incidents, History, Operational analytics** publish events or read marts.

Reservation expiry is one EventBridge Scheduler schedule per reservation (ADR-0003); TTL only deletes
the outbox items.

## Data lake

Microservices never use the data lake as a transactional database: it is the complete history, for analytics,
audit and rebuilding marts. The view `DataLake` of [architecture](architecture/README.md) draws the path of an event.

| Zone | Written by | Content |
| --- | --- | --- |
| `raw/events/`, `raw/telemetry/` | `ingest-events` (bus events), Firehose (telemetry) | every event as received, JSON, by day of arrival and event type. Nothing is changed or deleted. |
| `trusted/events/` | `validate-events` | events that respect `documents/contracts/events.schema.json`, with the same columns for every type, by the UTC day they happened and event type. May hold an event more than once. |
| `rejected/events/` | `validate-events` | events that break their contract or are dated after they arrived, with the list of what is wrong |
| `curated/events/` | `curate-events` | Parquet, each event once, in `day=<UTC day it happened>/run=<version>/domain=<topic>/`. The catalog shows one version of each day ([ADR-0009](adr/0009-use-athena-instead-of-glue-jobs.md), "The folders of `curated/`"). |
| `curated/profiles/` | `build-profiles` (planned) | profiles snapshot (restricted, own prefix and KMS key) |

Two tables of the Glue catalog make them queryable from Athena. Their columns are in
`applications/backend/data-lake/infra/modules/data_lake/main.tf`:

| Table | What it is for |
| --- | --- |
| `trusted_events` | Checking one event or a doubt about the data. It is JSON and may have duplicates, so nothing is built on it except `curated_events`. |
| `curated_events` | Everything else. The fields that marts filter or group by are columns (`user_id`, `vehicle_id`, `ride_id`, `from_zone_id`...), the whole content is in `data` as JSON text, and `event_domain` separates `users`, `fleet`, `reservations`, `rides`, `maintenance`, `operations`, `demand` and `zones`. |

**Always filter by `day`.** It is a partition of both tables: without it, Athena reads the whole history, and the
workgroup stops the query at 1 GB. How events reach each zone, how often and why is in
[ADR-0009](adr/0009-use-athena-instead-of-glue-jobs.md).

No personal data reaches `raw/`: events carry the `userId` only (ADR-0004), so an erasure request rewrites
`curated/profiles` and Cognito, not years of raw files.

## Data marts

Only mart builders write marts. Services read them, and a mart may inform a decision only if a wrong answer is
caught and fixed afterwards (ADR-0003).

| Mart | Kind | Technology | Built by | Read by |
| --- | --- | --- | --- | --- |
| `fleet-mart` | Fast (1-2 s) | DynamoDB, geohash GSI | `build-fleet-mart`, `build-telemetry` | Availability, Inventory, Telemetry, Reservations, Rides, Maintenance, Relocation, Acquisitions, History, Analytics |
| `rides-mart` | Fast | DynamoDB | `build-rides-mart` | Rides, Telemetry, Relocation, History, Analytics |
| `booking-mart` | Fast | DynamoDB | `build-booking-mart` | History, Analytics |
| `alerts-mart` | Fast | DynamoDB | `build-alerts-mart` | Notifications |
| `zone-catalog` | Fast | DynamoDB, key `zoneId`, sparse GSI `by-kind` | `build-zone-catalog` | Zones, Rides, Telemetry, Relocation (through a cache) |
| `users-mart` | Analytical (minutes) | Athena over `curated/` | `build-analytics` | Profiles, Notifications, History, Analytics |
| `maintenance-mart` | Analytical | Athena | same | Maintenance orders, Availability, History, Analytics |
| `operations-mart` | Analytical | Athena | same | History, Analytics |
| `demand-mart` | Analytical | Athena | same | Relocation (`relocation-orders-find-hotspots`), Availability, Analytics |

`zone-catalog` is in DynamoDB and not in the lake because services read it to serve requests, and the assignment
(section 8) keeps the lake for history and analytics. Its builder stores an event only if its version is newer than
the stored one, and a deleted zone keeps its item without `kind`, so a late event cannot bring it back.

The Demand mart informs relocation: every 5 minutes `relocation-orders-find-hotspots` compares free vehicles
with each parking zone's capacity and expected demand, emits `DemandHotspotDetected` and proposes orders. A
wrong proposal is harmless: a crew reviews and accepts it with a versioned write.

## Pending

- **Exact keys and indexes** of the three tables (attributes above), and the access-pattern table per service
  (method -> DynamoDB operation).
- **Mart keys**, including the Fleet mart's geohash GSI for nearby search.
- **Initial load (seeds):** zones, vehicles and demo users (in Cognito), with their command and their reset. Each service loads its
  own data, because nobody else may write its table.
