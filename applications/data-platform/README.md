# data-platform

The analytical layer, separate from the operational microservices (assignment §8): it ingests every event into the S3
data lake and builds the data marts from it. Its Lambdas (`data-platform-*`) are in the generated tables of
[applications/README.md](../README.md#functions). The lake holds the complete history, so every mart can be rebuilt from it.

## Data lake

Microservices never use the data lake as a transactional database: it is the complete history, for analytics,
audit and rebuilding marts.

| Zone | Written by | Content |
| --- | --- | --- |
| `raw/` | `data-platform-ingest` (bus events), Firehose (telemetry, `raw/telemetry`) | every event as received, JSON, partitioned by date and event type. Append-only. |
| `trusted/` | `data-platform-validate` | events validated against `documents/contracts/events.schema.json`; invalid ones set aside |
| `curated/` | `data-platform-curate`, `data-platform-build-profiles` | Parquet by domain in the Glue catalog; `curated/profiles` (restricted, own prefix and KMS key) |

No personal data reaches `raw/`: events carry the `userId` only (ADR-0004), so an erasure request rewrites
`curated/profiles` and Cognito, not years of raw files.

## Data marts

Only mart builders write marts. Services read them, and a mart may inform a decision only if a wrong answer is
caught and fixed afterwards (ADR-0003).

| Mart | Kind | Technology | Built by | Read by |
| --- | --- | --- | --- | --- |
| `fleet-mart` | Fast (1-2 s) | DynamoDB, geohash GSI | `data-platform-build-fleet-mart`, `-build-telemetry` | Availability, Inventory, Telemetry, Reservations, Rides, Maintenance, Relocation, Acquisitions, History, Analytics |
| `rides-mart` | Fast | DynamoDB | `data-platform-build-rides-mart` | Rides, Telemetry, Relocation, History, Analytics |
| `booking-mart` | Fast | DynamoDB | `data-platform-build-booking-mart` | History, Analytics |
| `alerts-mart` | Fast | DynamoDB | `data-platform-build-alerts-mart` | Notifications |
| `zone-catalog` | Fast | DynamoDB, key `zoneId`, sparse GSI `by-kind` | `data-platform-build-zone-catalog` | Zones, Rides, Telemetry, Relocation (through a cache) |
| `users-mart` | Analytical (minutes) | Athena over `curated/` | `data-platform-build-analytics` | Profiles, Notifications, History, Analytics |
| `maintenance-mart` | Analytical | Athena | same | Maintenance orders, Availability, History, Analytics |
| `operations-mart` | Analytical | Athena | same | History, Analytics |
| `demand-mart` | Analytical | Athena | same | Relocation (`relocation-orders-find-hotspots`), Availability, Analytics |

`zone-catalog` is in DynamoDB and not in the lake because services read it to serve requests, and the assignment
(section 8) keeps the lake for history and analytics. Its builder stores an event only if its version is newer than
the stored one, and a deleted zone keeps its item without `kind`, so a late event cannot bring it back.

The Demand mart informs relocation: see [relocation-orders](../relocation-orders/README.md).

## Pending

- **Mart keys**, including the Fleet mart's geohash GSI for nearby search.
- **Initial load:** zones, vehicles and demo users (in Cognito), with their command and their reset.
