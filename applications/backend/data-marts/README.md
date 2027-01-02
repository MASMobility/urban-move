# data-marts

The Lambdas that build the data marts, and the databases they fill. A mart answers questions about what has happened. It is built from
the data lake: services and dashboards read the marts, never the lake. This README says what each mart holds, how to ask it, and
why each decision was taken.

**Status:** decided by Alejandra Rodríguez on 2026-12-30; the team has not confirmed it yet. Seven marts are built and tested on AWS
Emulator, and none has run on AWS. The Users mart waits for Cognito.

```
data-marts/
├── architecture/
│   ├── shared/                   # what the builders share: reading the lake, writing DynamoDB, replacing the tables of orders
│   └── build-<mart>-mart/        # one Maven module and one jar per mart
├── infra/                        # the databases and the Lambdas, with their own Terraform state
│   └── modules/                  # private_network, aurora_serverless, neptune_serverless, orders_bucket
└── integration-tests/            # the builders against real databases, on the emulator
```

## The marts at a glance

| Mart | Question it answers (§8.2 of the assignment) | Technology |
| --- | --- | --- |
| Users | How many users are active? Who rides or cancels the most? | Aurora, not built yet |
| [Bookings](#bookings) | How many reservations expire? Where are vehicles reserved and then not used? | DynamoDB |
| [Rides](#rides) | Which origins and destinations are the most frequent? How long do rides take? | Neptune |
| [Fleet](#fleet) | How many vehicles are available, in use, charging or in repair in each zone? | Aurora Serverless (PostgreSQL) |
| [Maintenance](#maintenance) | What needs a recharge or a repair? How long is it out of service? | Parquet, read with Athena |
| [Relocation](#relocation) | Which relocation orders are created? How many are completed, and how late? | Parquet, read with Athena |
| [Demand](#demand) | Which zones win or lose vehicles, by hour and vehicle type? | DynamoDB |
| **[Zones](#zones)** | Which zones exist, and what is each one like now? | DynamoDB |

## What each mart holds, and how to ask it

The commands use the names of the `dev` environment. Every query below has been run on the emulator.

### Fleet

Two tables in the database `marts`. They say the same at two scales: the photo of each day, and every change during the day.

`fleet.vehicle_days`: **one row per vehicle and day**, with its state at the end of that day. The last day is the fleet now.

| Column | Content |
| --- | --- |
| `day`, `vehicle_id` | The key |
| `vehicle_type`, `model`, `serial_number`, `purchased_on` | What the vehicle is |
| `zone_id` | Where it is |
| `status`, `status_since` | Its status ([vehicle-states.md](../../../documents/vehicle-states.md)) and since when |
| `low_battery` | Whether it waits for a recharge |
| `status_after_ride` | The status that waits for the open ride to finish; only the builder uses it |

`fleet.vehicle_changes`: **one row each time a vehicle changes its status or its zone**.

| Column | Content |
| --- | --- |
| `vehicle_id`, `changed_at` | The key; the moment is in UTC |
| `status`, `zone_id` | How the vehicle was and where, from that moment until its next row |

```sql
-- The fleet now, by zone, type and status
SELECT zone_id, vehicle_type, status, count(*) AS vehicles
FROM fleet.vehicle_days
WHERE day = (SELECT max(day) FROM fleet.vehicle_days)
GROUP BY zone_id, vehicle_type, status;

-- Share of the fleet that was available at the end of each day
SELECT day, round(100.0 * count(*) FILTER (WHERE status = 'available') / count(*), 1) AS available_pct
FROM fleet.vehicle_days
WHERE status <> 'retired'
GROUP BY day
ORDER BY day;

-- Free vehicles in each zone at a past moment: the last change of each vehicle before it
SELECT zone_id, count(*) AS free_vehicles
FROM fleet.vehicle_changes AS change
WHERE status = 'available'
  AND changed_at = (
    SELECT max(changed_at) FROM fleet.vehicle_changes
    WHERE vehicle_id = change.vehicle_id AND changed_at <= CAST('2026-12-13 10:00' AS timestamp)
  )
GROUP BY zone_id;

-- From when to when a vehicle was in each status and zone (the last one has no end)
SELECT status, zone_id, changed_at AS started_at, lead(changed_at) OVER (ORDER BY changed_at) AS ended_at
FROM fleet.vehicle_changes
WHERE vehicle_id = 'vehicle-1'
ORDER BY changed_at;
```

From the terminal (the first query after a pause takes about 15 seconds):

```bash
cluster="aws rds describe-db-clusters --db-cluster-identifier urbanmove-dev-marts --output text --query"
aws rds-data execute-statement --database marts --format-records-as JSON \
  --resource-arn "$($cluster 'DBClusters[0].DBClusterArn')" \
  --secret-arn "$($cluster 'DBClusters[0].MasterUserSecret.SecretArn')" \
  --sql "SELECT vehicle_id, zone_id, status FROM fleet.vehicle_days WHERE day = (SELECT max(day) FROM fleet.vehicle_days)"
```

### Bookings

`bookings-mart`: **one item per reservation**.

| Attribute | Content |
| --- | --- |
| `reservationId` | The key |
| `userId`, `reservedAt` | The key of the index `by-user` |
| `vehicleId`, `zoneId` | What was reserved, and where |
| `status` | `pending`, `active`, `converted` (it became a ride), `cancelled` or `expired` |
| `expiresAt`, `confirmedAt`, `endedAt`, `cancelReason` | When each thing happened, and why it was cancelled |

`bookings-totals-mart`: **one item per day and zone**, with how many reservations were `made` and how many of them are in each status.

```bash
# The reservations of a user, the newest first
aws dynamodb query --table-name urbanmove-dev-bookings-mart --index-name by-user --no-scan-index-forward \
  --key-condition-expression "userId = :user AND reservedAt >= :from" \
  --expression-attribute-values '{":user":{"S":"user-1"},":from":{"S":"2026-12-01"}}'

# How the reservations of a day ended in each zone: where converted is far below made, vehicles are reserved and not used
aws dynamodb query --table-name urbanmove-dev-bookings-totals-mart --key-condition-expression "#day = :day" \
  --expression-attribute-names '{"#day":"day"}' --expression-attribute-values '{":day":{"S":"2026-12-13"}}'
```

### Demand

`demand-mart`: **one item per zone and hour**. An hour in which nothing happened has no item: whoever reads it counts it as zero.

| Attribute | Content |
| --- | --- |
| `zoneId`, `hour` | The key; the hour is written `2026-12-13T10` |
| `day` | The key of the index `by-day`, with `hour` |
| `reservations`, `departures`, `arrivals` | Reservations made, rides that started and rides that finished there |
| `balance` | Arrivals minus departures: below zero, the zone lost vehicles |
| `alerts` | Users who asked to be told when a vehicle is free there: demand that no reservation shows. It is 0 until Notifications publishes `AvailabilityAlertCreated` |
| `byVehicleType` | The same five numbers for each vehicle type. An alert for any vehicle counts in the type `any` |

```bash
# One zone during a day
aws dynamodb query --table-name urbanmove-dev-demand-mart \
  --key-condition-expression "zoneId = :zone AND #hour BETWEEN :from AND :to" --expression-attribute-names '{"#hour":"hour"}' \
  --expression-attribute-values '{":zone":{"S":"zone-a"},":from":{"S":"2026-12-13T00"},":to":{"S":"2026-12-13T23"}}'

# Every zone on one day
aws dynamodb query --table-name urbanmove-dev-demand-mart --index-name by-day --key-condition-expression "#day = :day" \
  --expression-attribute-names '{"#day":"day"}' --expression-attribute-values '{":day":{"S":"2026-12-13"}}'
```

### Zones

`zones-mart`: **one item per zone**, with its last version.

| Attribute | Content |
| --- | --- |
| `zoneId` | The key |
| `kind` | `operating_area` or `parking_zone`; the key of the index `by-kind`. A deleted zone loses it |
| `name`, `parentZoneId`, `capacity` | What the zone is; `capacity` is the number of vehicles it should have |
| `geometry` | The whole area of the zone, as GeoJSON text |
| `restrictions` | The list of areas inside the zone that have their own parking rule |
| `version`, `updatedAt`, `deletedAt` | Which change was the last one |

Each restriction is drawn on top of the zone, with its own shape:

| Field | Content |
| --- | --- |
| `restrictionId`, `name` | Which one it is: "Hospital entrance" |
| `type` | `no_parking` (nobody may park there) or `parking_hours` (only during its schedule) |
| `geometry` | Its own area, as GeoJSON text |
| `schedule` | `days`, `from` and `to`, in local time. `parking_hours` always has one; in `no_parking`, it says when it applies, and without it, always |

A change that brings `restrictions` replaces the whole list. One that does not mention them leaves them as they were.

```bash
# Every parking zone
aws dynamodb query --table-name urbanmove-dev-zones-mart --index-name by-kind --key-condition-expression "kind = :kind" \
  --expression-attribute-values '{":kind":{"S":"parking_zone"}}'
```

### Rides

A graph: the zones are nodes, and **each finished ride is a line** from the zone where it started to the one where it ended.

| Element | Properties |
| --- | --- |
| `(:Zone)` | `zoneId` |
| `-[:RIDE]->` | `rideId`, `userId`, `vehicleId`, `day`, `startedAt`, `finishedAt`, `durationMin`, `costCents`, `distanceKm`. Every cost is in whole cents, so adding them is exact: 3.50 € is 350 |

```cypher
// The most frequent origins and destinations, and how long those rides take
MATCH (origin:Zone)-[ride:RIDE]->(destination:Zone)
WHERE ride.day >= '2026-12-01'
RETURN origin.zoneId AS origin, destination.zoneId AS destination, count(ride) AS rides, avg(ride.durationMin) AS minutes
ORDER BY rides DESC LIMIT 10

// Trips in two steps: the same user takes another ride where the first one ended
MATCH (a:Zone)-[first:RIDE]->(b:Zone)-[second:RIDE]->(c:Zone)
WHERE first.userId = second.userId AND first.day = second.day AND first.finishedAt <= second.startedAt
RETURN a.zoneId AS origin, b.zoneId AS change, c.zoneId AS destination, count(*) AS trips
ORDER BY trips DESC LIMIT 10

// Who rides the most
MATCH ()-[ride:RIDE]->()
WHERE ride.day >= '2026-12-01'
RETURN ride.userId AS user, count(ride) AS rides, sum(ride.costCents) / 100.0 AS euros
ORDER BY rides DESC LIMIT 10
```

Neptune only answers from inside its private network, so on AWS these queries are sent from a Lambda that runs there. On the emulator:

```bash
aws neptunedata execute-open-cypher-query --endpoint-url https://127.0.0.1:9297 --open-cypher-query "MATCH (zone:Zone) RETURN zone.zoneId"
```

### Maintenance

Two tables of the Glue database `urbanmove_dev_orders`:

| Table | One row per | Columns |
| --- | --- | --- |
| `maintenance_orders` | order | `order_id`, `vehicle_id`, `task_type`, `reason`, `incident_id`, `zone_id`, `status`, `assigned_to`, `opened_at`, `started_at`, `ready_at`, `closed_at`, `minutes_out_of_service` |
| `incidents` | reported incident | `incident_id`, `vehicle_id`, `ride_id`, `category`, `reported_by`, `reporter_role`, `description`, `reported_at` |

```sql
-- How long vehicles are out of service, by type of task
SELECT task_type, count(*) AS orders, round(avg(minutes_out_of_service)) AS avg_minutes
FROM maintenance_orders
WHERE status = 'completed'
GROUP BY task_type;

-- Incidents of each month by category
SELECT date_trunc('month', reported_at) AS month, category, count(*) AS incidents
FROM incidents
GROUP BY 1, 2
ORDER BY 1, 3 DESC;
```

### Relocation

Table `relocation_orders` of the same Glue database, **one row per order**: `order_id`, `from_zone_id`, `to_zone_id`, `source` (`manual` or
`demand_rule`), `hotspot_event_id`, `vehicle_ids`, `vehicle_count`, `status`, `assigned_crew`, `created_at`, `assigned_at`, `started_at`,
`closed_at`, `minutes_until_started` and `minutes_moving`.

```sql
-- How many orders are created and completed, and how late they start
SELECT source, count(*) AS created, count_if(status = 'completed') AS completed, round(avg(minutes_until_started)) AS avg_delay
FROM relocation_orders
GROUP BY source;
```

The two marts of orders are asked in the Athena console, choosing the workgroup `urbanmove-dev-lake` and the database, or from the terminal:

```bash
aws athena start-query-execution --work-group urbanmove-dev-lake \
  --query-execution-context Database=urbanmove_dev_orders --query-string "SELECT status, count(*) FROM relocation_orders GROUP BY status"
aws athena get-query-results --query-execution-id <the id it returns>
```

## Combining marts for the dashboards

Each mart answers the questions of its domain. **The harder questions combine several**, and that is the job of who asks: Operational
analytics for the dashboards, and Relocation orders for its rule. No mart is built from other marts. Aurora, DynamoDB, Neptune and Athena
cannot be joined in one query, so the function reads each mart and joins them in code, by zone, vehicle, user or day.

| Decision | Marts it combines |
| --- | --- |
| Where to move vehicles from and to | Fleet (free now), Zones (capacity), Demand (balance of that hour on past days) and Rides (where they will come back from) |
| Which vehicles to check first | Maintenance (past repairs and incidents), Rides (how much each one is used) and Fleet (model, age) |
| Which zones have problems | Maintenance (incidents), Fleet (zone of the vehicle that day) and Bookings (cancelled and expired) |
| How many vehicles were probably stolen | Maintenance (incidents of category `missing`) and Fleet (which of those vehicles were retired afterwards) |
| Whether relocations work | Relocation (when each one finished) and Demand (the zone, before and after) |
| How much demand a zone will have | Demand (same hour and weekday), Fleet (whether there were free vehicles at that hour), Zones and Rides (which zones feed it) |

The last one shows why Fleet keeps every change. An hour with no reservations means two different things:

| Demand says | Fleet says | What happened |
| --- | --- | --- |
| 0 reservations | 6 free vehicles | Nobody wanted one |
| 0 reservations | 0 free vehicles | Somebody may have wanted one, and there was none |

### What combining cannot give

These facts are in the lake but in no mart. They are left out for now:

| Missing | What it would give | Where it would go |
| --- | --- | --- |
| The exact reason of a retirement (`stolen`, `sold`, `end_of_life`, `irreparable`) | The exact number of stolen vehicles. Without it, the one that nobody reported as missing is not counted | Fleet |
| Battery warnings and anomalies | Predicting breakdowns; kilometres and battery level are in `curated_telemetry`, and no mart reads them yet | Maintenance |

A prediction also needs weeks of history with realistic patterns, so the simulated data must have them: rush hours, weekends and zones that
behave differently.

## How a mart is built

```
curated/ changes ──> curate-events ──{"days": [...]}──> build-<mart>-mart ──SQL──> Athena ──> its database
```

1. `curate-events` rebuilds some days of the lake and starts every builder with the list of those days. It does not wait.
2. The builder asks Athena for those days and writes the result. Athena runs the query; the Lambda only sends it.
3. What it writes replaces what was there for those days, so repeating a build changes nothing.

| Mart | What is rebuilt when a day changes |
| --- | --- |
| Fleet | That day and the ones after it, because each day starts where the previous one ended |
| Bookings | The reservations made that day and the day before, which may end after midnight |
| Demand | The hours of that day |
| Zones | The zones that changed that day |
| Rides | The rides finished that day |
| Maintenance, Relocation | Everything: an order lasts several days and there are few |

## Decisions

### Technology for each mart

| Mart | Technology | Why |
| --- | --- | --- |
| Users, Fleet | Aurora Serverless | People and vehicles are records with fixed fields that are filtered, sorted and joined: which vehicles of a model are in repair |
| Bookings, Demand | DynamoDB | The questions are known: the bookings of a user, the demand of a zone at an hour. The totals are calculated when the mart is built |
| Zones | DynamoDB | Few records, read by their id, that hardly ever change |
| Rides | Neptune | Zones joined by rides are a graph: frequent flows, and trips with several steps |
| Maintenance, Relocation | Parquet in their own bucket, with Athena | Finished work, read from time to time and by period. It costs almost nothing when nobody looks |

### Neptune in a private network

Neptune can also have a public address since version 1.4.6, which would save the network. We prefer that nobody can reach it from the
internet, although it always asks for IAM. Only `build-rides-mart` runs in that network, and its only way out is a private door (VPC endpoint) to
Athena.

### The orders in their own bucket

`urbanmove-<env>-orders-<account id>`, with the folders `maintenance/` and `relocation/`. It is not the bucket of the lake, so whoever reads
orders gets no permission on the events. The account id is in the name because bucket names are unique across AWS.

### How the builders work

- **One Lambda per mart.** If one fails, the others finish.
- **The rules of a vehicle are in Java, not in SQL.** The state depends on the order of the events, so `build-fleet-mart` replays them one by
  one, starting from the last day already stored. The same replay writes the end of each day and every change.
- **The rules of an order are in Java too.** Athena only collects what happened to each order; `MaintenanceOrderRules` and
  `RelocationOrderRules` decide its status, when it closed and its minutes. They are tested without Athena, and stay the same if we ever
  replace it. The cost: every order passes through the Lambda on each rebuild, which is fine for thousands of orders, not for millions.
- **The orders are written in two steps.** Java saves them as JSON (`maintenance_orders_json`, `relocation_orders_json`) and Athena copies
  them to Parquet. Java would need a library of about 30 MB to write Parquet, and the extra query takes seconds in a mart that is minutes
  behind. Nobody should query the JSON tables. The incidents have no rules, so Athena writes them in one step.
- **The builder creates the SQL tables, Terraform does not.** Terraform creates the Aurora cluster and an empty database;
  `fleet-schema.sql` creates the tables the first time.
- **Only Zones compares versions.** The other marts are calculated again from all the events of a day. A zone keeps what an old event said
  and changes only the fields of the new one, so an older event must not win.
- **A deleted zone keeps its item without `kind`.** It leaves the index `by-kind`, and an older event cannot bring it back.
- **The marts of orders never show half a rebuild.** Each one writes a new folder and then moves the only partition of its table
  (`snapshot = 'latest'`) to it. The old folder is deleted by the first rebuild after an hour, when no query can still be reading it.
- **Vehicle types come from the purchase**, wherever it is in the history, so `demand.sql` is the only daily query that does not
  limit that part by day. It reads three columns.

### What these decisions cost

- A finished ride takes up to 20 minutes to appear in the history. `api.json` still promises a few seconds, and must change.
- A service that needs something from another one right now keeps its own copy from events: Reservations, the vehicles off the street; Rides,
  the zones.
- Neptune does not pause: its minimum (1 NCU) and its VPC endpoint are paid while they exist. **Destroy them after each test.**
- The first query to a paused Aurora waits about 15 seconds, and 30 or more after a day without use. API Gateway stops at 30.

## Rebuilding, and what to do when a builder fails

Lambda tries each call three times, and then the alarm `<function>-failing` warns. The days of that call are not tried again
until something new arrives for them. After fixing the cause, or to load the marts for the first time, rebuild the days that
are missing from the lake, which starts every builder:

```bash
aws lambda invoke --function-name urbanmove-dev-curate-events:live \
  --cli-binary-format raw-in-base64-out --payload '{"from":"2026-12-01","to":"2026-12-30"}' /dev/stdout
```

## Pending

- **Users mart**, with Cognito.
- **Reading Rides together with other marts.** A function that uses Neptune runs in its private network, whose only way out is Athena, so it
  cannot reach DynamoDB or Aurora. `relocation-orders-find-hotspots`, `analytics-get-kpis` and three more need it: open those ways out
  (VPC endpoints), or let one small function read Neptune for the others.
- **Position, kilometres and battery level of each vehicle**: they are in `curated_telemetry`, and no mart reads them yet.
- **Read-only users in Aurora** for the services that will read Fleet. Today only its builder connects, as the owner.
- **`api.json`** names the old marts in `x-reads-marts`.
