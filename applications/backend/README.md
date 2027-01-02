# backend

Java Lambdas, one Lambda per handler (ADR-0002). There are two kinds:

- **Lambdas of a microservice**: 15 services, one Maven module each (`services/<service>/architecture/`).
- **Independent Lambdas**: one Maven module each (`data-lake/architecture/<name>/` and
  `data-marts/architecture/<name>/`). They belong to no microservice and have no API: something happens (an event, a new file, the clock) and they run. They are the steps of the data lake and the
  mart builders.

The design is in `documents/adr/` and `documents/contracts/`. A service owns a DynamoDB table only for what cannot wait or has a race; today, `reservations`, `maintenance-orders` and `relocation-orders` (ADR-0003). Everything else is read from the [marts](data-marts/README.md).
Users and roles live in Cognito (ADR-0004), and roles are the Cognito groups `users`, `staff` and `admin`.

HTTP routes, roles, mart reads and emitted events follow `documents/contracts/api.json` (`x-roles`,
`x-reads-marts`, `x-emits-events`); consumers follow `documents/contracts/events.json`. Two deliberate gaps:

- `POST /telemetry/readings` is not in the table of routes because no Lambda answers it: API Gateway puts the package on the queue of
  `telemetry-report-readings` ([ADR-0010](../../documents/adr/0010-use-sqs-instead-of-kinesis-for-telemetry.md)). The route is created only when the authorizer
  `telemetry-authorize-device` exists, and it is still `planned`.
- `UserRegistered` is emitted by the Cognito PostConfirmation trigger (`identity-on-confirmation`),
  not by `POST /identity/register/confirm`, so it is published once.

## Layout, build and tests

```text
applications/backend/
├── functions.json    # every function: trigger, permissions, events
├── pom.xml           # versions and plugins shared by all the modules
├── mvnw, mvnw.cmd    # Maven Wrapper: no need to install Maven
├── services/<service>/       # one folder per microservice (`telemetry` has code; the three with a table have only their infra/)
│   ├── architecture/         # its code: one Maven module and one jar, with a Lambda per handler
│   ├── infra/                # its Terraform
│   └── integration-tests/    # its Lambdas together, against real resources
├── data-lake/
│   ├── architecture/         # the steps of the lake, one folder and one jar each
│   │   ├── ingest-events/    # bus events to raw/
│   │   ├── validate-events/  # raw/ to trusted/ or rejected/
│   │   ├── curate-events/    # trusted/ to curated/, and when it is worth doing
│   │   ├── curate-telemetry/ # the same for the readings of the vehicles, once an hour
│   │   └── shared/           # library of the lake: how its files are named, access to its bucket, and how a day is rebuilt
│   ├── infra/                # its Terraform: bucket, catalog, Athena and its Lambdas
│   └── integration-tests/    # the steps together (below)
├── data-marts/       # the mart builders and their databases, with the same folders (its README explains each one)
├── quality-checks/   # what looks at the whole backend: the hexagonal structure and the coverage report
└── shared/           # library for any Lambda: access to S3, JSON, log, queue messages, publishing events. Nothing about one part of the system
```

Every component has the same three folders: `architecture/` is what it does, `infra/` is where it runs, and
`integration-tests/` checks both together.

**Where a Lambda goes.** If it works with the data of a service, it belongs to that service, also when an event or the clock
starts it: `reservations-expire-reservation` changes the table of Reservations, and nobody else may touch it (ADR-0003). If it
belongs to no service, it goes in `data-lake/` or `data-marts/`. Its folder and its name do not end in `-lambda`, because every
function of `functions.json` is one; what marks it in the code is its class, which ends in `Handler`.

Do not confuse two layers with similar names: `adapters/out` (inside `architecture/`) is Java code that talks to AWS, and `infra/` is the Terraform that
creates what it talks to. Every microservice, the data lake and the data marts have their own `infra/`
([ADR-0008](../../documents/adr/0008-give-each-component-its-own-terraform.md)).

Inside a Lambda, AWS calls only the class whose name ends in `Handler`. The other classes travel in the same jar and the
handler uses them.

## Hexagonal structure

Every Lambda has the same packages, and every microservice will have them too. Dependencies point inwards: AWS knows our
rules, our rules do not know AWS.

```text
com.urbanmove.datalake.<name>/    # com.urbanmove.<service>/ in a service, com.urbanmove.datamarts.<name>/ in a mart builder
├── domain/model/    # what we talk about: CurationRun, DayWindow, TrustedCheckedEvent
├── domain/rules/    # decisions that need only data: RebuildThreshold, RunRetention
├── ports/in/        # what others can ask this Lambda to do: EventCurator
├── ports/out/       # what it needs from outside, in its own words: CuratedCatalog, CuratedDayWriter
├── application/     # the use case: applies the rules and calls the ports
├── adapters/in/     # who calls: the handler, and the translation of queue messages and requests
├── adapters/out/    # who answers: S3, Athena, Glue, Lambda, the JSON files
└── configuration/   # reads the environment and chooses the adapter of each port
```

| Package | May use |
|---|---|
| `domain` | Java and `domain` |
| `ports` | the above and `ports` |
| `application` | the above and `application` |
| `adapters/in`, `adapters/out` | anything except each other |
| `configuration` | anything |

A package exists only if it has something: `ingest-events` has no `domain/rules`. The two `shared` follow them too; the general one adds
`adapters/` for what both sides use (JSON and files of the jar). `HexagonalStructureTest` checks the whole
backend: it fails if a class breaks the table or is outside these packages.

## How the code is written

- **It reads like a book.** Methods have 1 to 4 lines and a name that says what they do. Classes are immutable (records),
  with streams instead of loops. There are no comments: the reasons are in this file and in the ADRs. Longer methods are
  only `try`/`catch` or one call to AWS split over several lines.
- **An interface where something can change.** A job has an interface when AWS is behind it, when it could be done in
  another way, or when the handler depends on it. A class with a single possible version is used directly.
- **A class name says its job.** It is a singular noun with two words or more: `JsonSerializer`, not `Json`;
  `LambdaConfiguration`, not `Settings`.
- **A class that implements an interface ends with the whole name of the interface**, ours or from AWS, also in the tests.
  `RebuildPolicy` is implemented by `TrafficOrTimeRebuildPolicy`, not `TrafficOrTimePolicy`, and `AthenaClient` by
  `FakeAthenaClient`, not `FakeAthena`. Lambda handlers are the exception: they end in `Handler` (`CurateEventsHandler`).
- **One class for each direction of a conversion**: `VehicleRowSerializer.write` and `VehicleRowDeserializer.read`, never both in one.

| Principle | Where it shows |
|---|---|
| Single responsibility | To curate a day, `RebuildPolicy` decides when to rebuild a day, `DayRebuilder` rebuilds it, `ReplacedRunCleaner` deletes old files and `MartRefresher` starts the marts. |
| Open/closed | Another reason to rebuild is another `RebuildPolicy`; moving from Athena to Glue is another `CuratedDayWriter`. `LakeEventCurator` does not change. |
| Liskov substitution | The tests replace S3 with `InMemoryObjectStore` and everything behaves the same. |
| Interface segregation | `ObjectReader`, `ObjectWriter`, `ObjectLister` and `ObjectRemover` are separate, so `ingest-events` can only write: the same limit as its IAM policy. |
| Dependency inversion | Only the factories in `configuration` choose AWS classes. The rules are tested in milliseconds, without an account. |

```bash
cd applications/backend
./mvnw test      # unit tests
./mvnw package   # tests and the jars that Terraform uploads: <module>/target/<name>.jar
```

**The event contract is part of the jar.** `validate-events` copies `documents/contracts/events.schema.json` when it is built, so a
change in the contract takes effect with the next deployment. A test fails if an event type of the contract has no
`event_domain` in `curate-events.sql`.

**A warning stops the build** (`-Xlint:all -Werror`). It is easier to keep at zero than to reduce later.

**Coverage (JaCoCo).** `./mvnw package` writes one report for all the modules together:
`quality-checks/target/site/jacoco-aggregate/index.html`. CI publishes it as the artifact `coverage-report`. No
minimum stops the build. `domain` and `application` should stay close to 100 %, because they need no AWS; `configuration`
stays low, because it only runs with a real environment. A new module must be added as a `provided` dependency in
`quality-checks/pom.xml`, or the report leaves it out.

### Which test goes where

| Test | What it checks | Where |
|---|---|---|
| Unit | One Lambda alone, without AWS | `src/test` of its module |
| Integration (its name ends in `IT`) | Several Lambdas of a component together, with real queues, buckets and tables | `integration-tests/` of the component, not one per Lambda |
| Structure and coverage | The whole backend | `quality-checks/` |

### Integration test of the data lake

`LakePipelineIT` publishes events on the deployed bus and checks what arrives at `curated_events`: duplicates removed,
invalid events in `rejected/`, nothing rebuilt when nothing is new. `TelemetryPipelineIT` does the same with the readings of the vehicles, starting at the queue of the Telemetry service. They only run on AWS Emulator and only when
`LAKE_PREFIX` is set; `./mvnw test` skips them. The emulator does not run Java functions, so the tests disable their triggers and
call the handlers themselves.

With the environment deployed on the emulator (`applications/infra-core/README.md`) and its `AWS_ENDPOINT_URL`, region and
credentials exported:

```bash
# Java does not read AWS_CA_BUNDLE: give it the emulator's certificate once
keytool -importcert -noprompt -alias emulator -file <ca.pem> -keystore <truststore.p12> -storetype PKCS12 -storepass changeit
export JAVA_TOOL_OPTIONS="-Djavax.net.ssl.trustStore=<truststore.p12> -Djavax.net.ssl.trustStorePassword=changeit"

export LAKE_PREFIX=urbanmove-dev
export BUCKET_DATALAKE=$LAKE_PREFIX-datalake-000000000000
export LAKE_DATABASE=urbanmove_dev_lake ATHENA_WORKGROUP=$LAKE_PREFIX-lake
export CURATE_MIN_NEW_EVENTS=1 CURATE_MAX_AGE_MINUTES=15
./mvnw -pl data-lake/integration-tests -am test -Dtest=LakePipelineIT,TelemetryPipelineIT -Dsurefire.failIfNoSpecifiedTests=false
```

### Integration test of the data marts

`MartBuildersIT` writes two days of events in the lake, runs `curate-events` and then every mart builder twice, and checks what each
database holds. It needs the lake and the marts deployed on the emulator, the variables above, and these:

```bash
cluster="aws rds describe-db-clusters --db-cluster-identifier $LAKE_PREFIX-marts --output text --query"
export AURORA_CLUSTER_ARN=$($cluster 'DBClusters[0].DBClusterArn') AURORA_DATABASE=marts
export AURORA_SECRET_ARN=$($cluster 'DBClusters[0].MasterUserSecret.SecretArn')
export NEPTUNE_ENDPOINT=127.0.0.1:9297 BUCKET_ORDERS=$LAKE_PREFIX-orders-000000000000 ORDERS_DATABASE=urbanmove_dev_orders
for mart in bookings bookings-totals demand zones; do
  export "TABLE_$(echo "$mart" | tr 'a-z-' 'A-Z_')_MART=$LAKE_PREFIX-$mart-mart"
done
./mvnw -pl data-marts/integration-tests -am test -Dtest=MartBuildersIT -Dsurefire.failIfNoSpecifiedTests=false
```

### Rebuilding past days of the lake

`curate-events` and `curate-telemetry` look at the last 7 days by themselves. For older days (events that arrived very late, or a fix in
the SQL), call one with a window of up to 31 days, both included:

```bash
aws lambda invoke --function-name urbanmove-dev-curate-events:live \
  --cli-binary-format raw-in-base64-out --cli-read-timeout 660 \
  --payload '{"from": "2026-12-01", "to": "2026-12-07"}' rebuilt.json
```

Each rebuild keeps the files it replaces until the next time that day is looked at: a few MB that readers do not see.

## Writing handlers for SnapStart

On AWS every Lambda starts from a snapshot of its initialized code (SnapStart, see `applications/infra-core/README.md`), and
many copies start from the same snapshot:

- Create SDK clients and load configuration in the constructor or in static fields: that work is then in the snapshot.
- Create ids, random values and timestamps inside the handler method, never during initialization, or every copy
  repeats them.
- Read secrets and temporary credentials again when they expire; do not keep them from initialization.

## Functions

Generated from `functions.json` (`node .claude/skills/functions-registry/scripts/functions.mjs sync`). Do not edit by hand.

### HTTP routes

<!-- functions:routes:start -->
| Method | Route | Function | Service | Who | Status | What it does |
| --- | --- | --- | --- | --- | --- | --- |
| POST | `/identity/register` | `identity-register-user` | identity | public | planned | Register a new user. |
| POST | `/identity/register/confirm` | `identity-confirm-registration` | identity | public | planned | Confirm a new account with the emailed code. |
| POST | `/identity/login` | `identity-login` | identity | public | planned | Log in with email and password (first step). |
| POST | `/identity/login/mfa` | `identity-complete-mfa-login` | identity | public | planned | Log in, second step: send the authenticator code. |
| POST | `/identity/mfa/setup` | `identity-start-mfa-setup` | identity | public | planned | Get the secret to enrol an authenticator app. |
| POST | `/identity/mfa/setup/verify` | `identity-verify-mfa-setup` | identity | public | planned | Confirm the enrolment with a first code and finish logging in. |
| POST | `/identity/refresh` | `identity-refresh-session` | identity | public | planned | Get new tokens from a refresh token. |
| POST | `/identity/logout` | `identity-logout` | identity | users, staff, admin | planned | Log out and revoke the session. |
| GET | `/identity/me` | `identity-get-current-user` | identity | users, staff, admin | planned | Current user's id and roles. |
| PUT | `/identity/users/{userId}/role` | `identity-set-user-role` | identity | admin | planned | Put a user in a Cognito group. |
| GET | `/profiles/me` | `profiles-get-my-profile` | profiles | users, staff, admin | planned | Get my profile. |
| PATCH | `/profiles/me` | `profiles-update-my-profile` | profiles | users, staff, admin | planned | Update my profile. |
| DELETE | `/profiles/me` | `profiles-deactivate-my-profile` | profiles | users, staff, admin | planned | Deactivate my account (logical delete). |
| GET | `/profiles/{userId}` | `profiles-get-profile` | profiles | admin | planned | Get any user's profile. |
| DELETE | `/profiles/{userId}` | `profiles-deactivate-profile` | profiles | admin | planned | Deactivate any user's account (logical delete). |
| GET | `/zones` | `zones-list-zones` | zones | public | planned | List operating areas and parking zones, with their restrictions. |
| GET | `/zones/lookup` | `zones-lookup-position` | zones | public | planned | Which zone a point is in, and whether a ride can end there. |
| GET | `/zones/{zoneId}` | `zones-get-zone` | zones | public | planned | Get a zone. |
| PUT | `/zones/{zoneId}` | `zones-upsert-zone` | zones | admin | planned | Create or replace a zone and its restrictions. |
| DELETE | `/zones/{zoneId}` | `zones-delete-zone` | zones | admin | planned | Delete a zone. |
| GET | `/inventory/vehicles` | `inventory-list-vehicles` | inventory | staff, admin | planned | List fleet assets. |
| GET | `/inventory/vehicles/{vehicleId}` | `inventory-get-vehicle` | inventory | staff, admin | planned | Get a vehicle asset. |
| POST | `/inventory/vehicles/{vehicleId}/retire` | `inventory-retire-vehicle` | inventory | admin | planned | Retire a vehicle from the fleet. |
| GET | `/availability/fleet` | `availability-list-fleet-state` | availability | staff, admin | planned | Search the fleet by operational status or condition. |
| GET | `/availability/fleet/{vehicleId}` | `availability-get-vehicle` | availability | users, staff, admin | planned | Get a vehicle's current state. |
| PUT | `/availability/fleet/{vehicleId}/status` | `availability-change-status` | availability | staff, admin | planned | Take a vehicle off the street without a task, or put it back. |
| GET | `/availability/zones` | `availability-list-zones` | availability | users, staff, admin | planned | Free vehicles per parking zone. |
| GET | `/availability/position` | `availability-search-vehicles` | availability | users, staff, admin | planned | Find free vehicles within a radius of a point. |
| GET | `/telemetry/vehicles/{vehicleId}` | `telemetry-get-vehicle-telemetry` | telemetry | staff, admin | planned | Latest battery, location and kilometres of a vehicle. |
| GET | `/telemetry/vehicles/{vehicleId}/battery` | `telemetry-get-vehicle-battery` | telemetry | users, staff, admin | planned | Latest battery level of a vehicle. |
| POST | `/reservations` | `reservations-create-reservation` | reservations | users | planned | Reserve a vehicle. |
| GET | `/reservations/active` | `reservations-get-active` | reservations | users | planned | My reservations in progress. |
| POST | `/reservations/{reservationId}/confirm` | `reservations-confirm-reservation` | reservations | users | planned | Confirm a pending reservation. |
| POST | `/reservations/{reservationId}/cancel` | `reservations-cancel-reservation` | reservations | users | planned | Cancel a reservation. |
| POST | `/rides` | `rides-start-ride` | rides | users | planned | Start a ride from a reservation. |
| GET | `/rides/active` | `rides-get-active-rides` | rides | users | planned | My rides in progress. |
| POST | `/rides/{rideId}/finish` | `rides-finish-ride` | rides | users | planned | Finish a ride. |
| GET | `/history/rides` | `history-get-my-ride-history` | history | users | planned | My rides, open and finished. |
| GET | `/history/rides/{rideId}` | `history-get-ride` | history | users, admin | planned | Get an open or finished ride. |
| GET | `/history/reservations` | `history-get-my-reservations` | history | users | planned | My reservations, current and past. |
| GET | `/history/reservations/{reservationId}` | `history-get-reservation` | history | users, admin | planned | Get a reservation. |
| GET | `/history/users/{userId}/reservations` | `history-get-user-reservations` | history | admin | planned | Reservations of a specific user. |
| GET | `/history/users/{userId}/rides` | `history-get-user-ride-history` | history | admin | planned | Rides of a specific user, open and finished. |
| GET | `/history/vehicles/{vehicleId}` | `history-get-vehicle-history` | history | staff, admin | planned | Maintenance and operations timeline of a vehicle. |
| GET | `/history/maintenance` | `history-list-maintenance-orders` | history | staff, admin | planned | All maintenance orders, current and past. |
| GET | `/history/maintenance/{orderId}` | `history-get-maintenance-order` | history | staff, admin | planned | Get a maintenance order. |
| GET | `/history/relocation` | `history-list-relocation-orders` | history | staff, admin | planned | All relocation orders, current and past. |
| GET | `/history/relocation/{orderId}` | `history-get-relocation-order` | history | staff, admin | planned | Get a relocation order. |
| GET | `/history/incidents` | `history-get-incident-history` | history | staff, admin | planned | History of reported incidents. |
| GET | `/history/incidents/{incidentId}` | `history-get-incident` | history | staff, admin | planned | Get a reported incident. |
| POST | `/incidents` | `incidents-report-incident` | incidents | users, staff | planned | Report an incident with a vehicle. |
| GET | `/maintenance/active` | `maintenance-orders-list-active` | maintenance-orders | staff, admin | planned | Maintenance orders open or in progress. |
| POST | `/maintenance` | `maintenance-orders-create` | maintenance-orders | staff, admin | planned | Register a repair, recharge or maintenance task and withdraw the vehicle. |
| PATCH | `/maintenance/{orderId}` | `maintenance-orders-update` | maintenance-orders | staff, admin | planned | Assign, start or complete an order. |
| GET | `/relocation/active` | `relocation-orders-list-active` | relocation-orders | staff, admin | planned | Relocation orders pending, assigned or in progress. |
| POST | `/relocation` | `relocation-orders-create` | relocation-orders | staff, admin | planned | Create a relocation order manually. |
| PATCH | `/relocation/{orderId}` | `relocation-orders-update` | relocation-orders | staff, admin | planned | Assign a crew, start or complete an order. |
| POST | `/acquisitions` | `acquisitions-register` | acquisitions | admin | planned | Register purchased or otherwise incorporated vehicles. |
| POST | `/notifications` | `notifications-send-notification` | notifications | admin | planned | Send a manual notification to users. |
| POST | `/notifications/devices` | `notifications-register-device` | notifications | users, staff, admin | planned | Register this phone for push notifications. |
| GET | `/notifications/subscriptions` | `notifications-list-my-alerts` | notifications | users | planned | List my availability alerts. |
| POST | `/notifications/subscriptions` | `notifications-create-alert` | notifications | users | planned | Notify me when a vehicle becomes available in a parking zone. |
| DELETE | `/notifications/subscriptions/{subscriptionId}` | `notifications-delete-alert` | notifications | users | planned | Delete an availability alert. |
| GET | `/analytics/kpis` | `analytics-get-kpis` | analytics | staff, admin | planned | Headline KPIs for a period. |
| GET | `/analytics/demand` | `analytics-get-demand` | analytics | staff, admin | planned | Reservations, trips and supply per zone, hour and vehicle type. |
| GET | `/analytics/fleet-health` | `analytics-get-fleet-health` | analytics | staff, admin | planned | Fleet status breakdown. |
| GET | `/analytics/zone-flows` | `analytics-get-zone-flows` | analytics | staff, admin | planned | Busiest zone-to-zone flows. |
| GET | `/analytics/zone-balance` | `analytics-get-zone-balance` | analytics | staff, admin | planned | Zones with surplus or shortage of vehicles right now. |
| GET | `/analytics/orders` | `analytics-get-order-summary` | analytics | staff, admin | planned | Maintenance and relocation orders counted by status. |
| GET | `/analytics/system-health` | `analytics-get-system-health` | analytics | admin | planned | Status, recent failures and failed events per microservice. |
| GET | `/analytics/vandalism` | `analytics-get-vandalism-by-zone` | analytics | staff, admin | planned | Vandalism per zone. |
<!-- functions:routes:end -->

### Event-driven and scheduled functions

<!-- functions:triggers:start -->
| Function | Service | Triggered by | Consumes | Publishes | Status | What it does |
| --- | --- | --- | --- | --- | --- | --- |
| `telemetry-report-readings` | telemetry | SQS `telemetry-readings`, filled by `POST /telemetry/readings` | — | `TelemetryReported`, `VehicleBatteryLow` | implemented | Publishes each reading that vehicles send as TelemetryReported, and VehicleBatteryLow when its battery is below 20 %. |
| `identity-on-confirmation` | identity | Cognito `PostConfirmation` | — | `UserRegistered` | planned | Cognito PostConfirmation trigger: adds the user to the users group and emits UserRegistered (userId only). |
| `identity-on-profile-deactivated` | identity | SQS `identity-events` | `ProfileDeactivated` | — | planned | Disables the Cognito user and signs them out of every device when the profile is deactivated. |
| `telemetry-authorize-device` | telemetry | API Gateway authorizer | — | — | planned | Lambda REQUEST authorizer for POST /telemetry/readings: checks the x-api-key header against the hashed device keys (result cached 300 s). |
| `telemetry-apply-rules` | telemetry | SQS `telemetry-rules-events` | `TelemetryReported` | `VehicleAnomalyDetected` | planned | Judges each reading against the previous one and the open ride; emits VehicleAnomalyDetected. |
| `reservations-convert-reservation` | reservations | Direct invoke from another function | — | `VehicleReserved`, `ReservationConfirmed` | planned | Called by Rides to start a ride: active (or, for ride-now, a new reservation) becomes converted; the item stays until RideFinished. |
| `reservations-expire-reservation` | reservations | EventBridge Scheduler (one schedule per item) | — | `ReservationExpired` | planned | Invoked by the reservation's one-time schedule; releases the item only if it is still that reservation and it has expired. |
| `reservations-on-ride-finished` | reservations | SQS `reservations-ride-events` | `RideFinished` | — | planned | Deletes the vehicle item when its ride finishes, only if the reservationId matches. |
| `reservations-compensate` | reservations | SQS `reservations-compensation-events` | `VehicleWithdrawnForMaintenance`, `RelocationOrderUpdated`, `VehicleStatusChanged`, `VehicleRetired`, `ProfileDeactivated` | `ReservationCancelled`, `VehicleReserved` | planned | Cancels a reservation whose vehicle or user was withdrawn, and reserves a similar vehicle nearby if one is free. |
| `maintenance-orders-detect` | maintenance-orders | SQS `maintenance-detection-events` | `VehicleBatteryLow`, `VehicleAnomalyDetected`, `IncidentReported` | `VehicleWithdrawnForMaintenance` | planned | Opens a recharge or repair order from telemetry rules and incidents, at most one open order per vehicle. |
| `maintenance-orders-check-mileage` | maintenance-orders | Scheduled `rate(1 hour)` | — | `VehicleWithdrawnForMaintenance` | planned | Opens scheduled-maintenance orders for vehicles past the kilometre threshold since their last maintenance. |
| `relocation-orders-find-hotspots` | relocation-orders | Scheduled `rate(5 minutes)` | — | `DemandHotspotDetected`, `RelocationOrderCreated` | planned | Compares free vehicles with each parking zone's capacity and expected demand; emits DemandHotspotDetected and proposes orders, except for zones that already have an open one. |
| `notifications-dispatch` | notifications | SQS `notifications-events` | `UserRegistered`, `VehicleStatusChanged`, `VehicleBatteryLow`, `VehicleAnomalyDetected`, `VehicleReserved`, `ReservationCancelled`, `ReservationExpired`, `RideFinished`, `IncidentReported`, `VehicleWithdrawnForMaintenance`, `MaintenanceOrderUpdated`, `VehicleReturnedToService`, `DemandHotspotDetected`, `RelocationOrderCreated`, `RelocationOrderCompleted` | `AvailabilityAlertClosed` | planned | Turns domain events into messages for users, staff and operations; closes availability alerts when a vehicle frees up. |
| `ingest-events` | — | SQS `ingest-events` | `UserRegistered`, `ProfileUpdated`, `ProfileDeactivated`, `ZoneChanged`, `VehiclePurchased`, `VehicleRetired`, `VehicleStatusChanged`, `TelemetryReported`, `VehicleBatteryLow`, `VehicleAnomalyDetected`, `VehicleReserved`, `ReservationConfirmed`, `ReservationCancelled`, `ReservationExpired`, `RideStarted`, `RideFinished`, `IncidentReported`, `VehicleWithdrawnForMaintenance`, `MaintenanceOrderUpdated`, `VehicleReturnedToService`, `DemandHotspotDetected`, `RelocationOrderCreated`, `RelocationOrderUpdated`, `RelocationOrderCompleted`, `AvailabilityAlertCreated`, `AvailabilityAlertClosed` | — | implemented | Groups the bus events in files and writes them to raw/ as they arrive, by day of arrival and event type. |
| `validate-events` | — | S3 `datalake/raw/events/` | — | — | implemented | Checks every event of a new raw/ file against events.schema.json: valid events go to trusted/, the others to rejected/ with the reason. |
| `curate-events` | — | Scheduled `rate(5 minutes)` | — | — | implemented | Rebuilds the last 7 days in curated/ as Parquet with Athena, each one only when it has 500 new events, or any new event and 15 minutes have passed; it can also rebuild a window of days. Then it starts every mart builder with the days that changed. |
| `curate-telemetry` | — | Scheduled `rate(1 hour)` | — | — | implemented | Rebuilds, among the last 7 days, the ones with new readings in curated/ as Parquet with Athena, once an hour; it can also rebuild a window of days. |
| `build-fleet-mart` | — | Direct invoke from another function | — | — | implemented | Replays the events of every vehicle from the first day that changed, and stores every change of status or zone, and the end of each day, in the Fleet mart. |
| `build-bookings-mart` | — | Direct invoke from another function | — | — | implemented | Stores the reservations made on the days that changed, how each one ended, and the totals of each day and zone, in the Bookings mart. |
| `build-demand-mart` | — | Direct invoke from another function | — | — | implemented | Counts the reservations, departures and arrivals of each zone, hour and vehicle type on the days that changed, and stores them in the Demand mart. |
| `build-zones-mart` | — | Direct invoke from another function | — | — | implemented | Applies the changes of the zones to the Zones mart; ignores versions older than the stored one. |
| `build-rides-mart` | — | Direct invoke from another function | — | — | implemented | Adds the rides finished on the days that changed to the Rides mart, a graph with zones as nodes and rides as edges. |
| `build-maintenance-mart` | — | Direct invoke from another function | — | — | implemented | Rewrites the maintenance orders and the incidents of the Maintenance mart as Parquet. |
| `build-relocation-mart` | — | Direct invoke from another function | — | — | implemented | Rewrites the relocation orders of the Relocation mart as Parquet. |
| `build-profiles` | — | SQS `profiles-snapshot-events` | `UserRegistered`, `ProfileUpdated`, `ProfileDeactivated` | — | planned | Rewrites the restricted curated/profiles table from Cognito (own prefix and KMS key). |
<!-- functions:triggers:end -->

### Permissions per function

<!-- functions:permissions:start -->
| Function | Data it touches | Publishes events |
| --- | --- | --- |
| `identity-register-user` | user-pool (Cognito: write) | no |
| `identity-confirm-registration` | user-pool (Cognito: write) | no |
| `identity-login` | user-pool (Cognito: read) | no |
| `identity-complete-mfa-login` | user-pool (Cognito: read) | no |
| `identity-start-mfa-setup` | user-pool (Cognito: write) | no |
| `identity-verify-mfa-setup` | user-pool (Cognito: write) | no |
| `identity-refresh-session` | user-pool (Cognito: read) | no |
| `identity-logout` | user-pool (Cognito: write) | no |
| `identity-get-current-user` | user-pool (Cognito: read) | no |
| `identity-set-user-role` | user-pool (Cognito: write) | no |
| `profiles-get-my-profile` | users-mart (Aurora: read), user-pool (Cognito: read) | no |
| `profiles-update-my-profile` | user-pool (Cognito: write) | yes |
| `profiles-deactivate-my-profile` | user-pool (Cognito: write) | yes |
| `profiles-get-profile` | users-mart (Aurora: read), user-pool (Cognito: read) | no |
| `profiles-deactivate-profile` | users-mart (Aurora: read), user-pool (Cognito: write) | yes |
| `zones-list-zones` | zones-mart (DynamoDB: read) | no |
| `zones-lookup-position` | zones-mart (DynamoDB: read) | no |
| `zones-get-zone` | zones-mart (DynamoDB: read) | no |
| `zones-upsert-zone` | zones-mart (DynamoDB: read) | yes |
| `zones-delete-zone` | zones-mart (DynamoDB: read) | yes |
| `inventory-list-vehicles` | fleet-mart (Aurora: read) | no |
| `inventory-get-vehicle` | fleet-mart (Aurora: read) | no |
| `inventory-retire-vehicle` | fleet-mart (Aurora: read) | yes |
| `availability-list-fleet-state` | availability (DynamoDB: read), maintenance-mart (Athena: read) | no |
| `availability-get-vehicle` | availability (DynamoDB: read) | no |
| `availability-change-status` | availability (DynamoDB: read and write) | yes |
| `availability-list-zones` | availability (DynamoDB: read) | no |
| `availability-search-vehicles` | availability (DynamoDB: read), demand-mart (DynamoDB: read) | no |
| `telemetry-report-readings` | — | yes |
| `telemetry-get-vehicle-telemetry` | fleet-mart (DynamoDB: read) | no |
| `telemetry-get-vehicle-battery` | fleet-mart (DynamoDB: read) | no |
| `reservations-create-reservation` | reservations (DynamoDB: read and write), reservation-expiry (Scheduler: write) | yes |
| `reservations-get-active` | reservations (DynamoDB: read) | no |
| `reservations-confirm-reservation` | reservations (DynamoDB: read and write), reservation-expiry (Scheduler: write) | yes |
| `reservations-cancel-reservation` | reservations (DynamoDB: read and write), reservation-expiry (Scheduler: write) | yes |
| `rides-start-ride` | rides (DynamoDB: read and write), reservations-convert-reservation (Lambda: write) | yes |
| `rides-get-active-rides` | rides (DynamoDB: read) | no |
| `rides-finish-ride` | rides (DynamoDB: read and write) | yes |
| `history-get-my-ride-history` | rides-mart (Neptune: read), users-mart (Aurora: read) | no |
| `history-get-ride` | rides-mart (Neptune: read) | no |
| `history-get-my-reservations` | bookings-mart (DynamoDB: read) | no |
| `history-get-reservation` | bookings-mart (DynamoDB: read) | no |
| `history-get-user-reservations` | bookings-mart (DynamoDB: read) | no |
| `history-get-user-ride-history` | rides-mart (Neptune: read), users-mart (Aurora: read) | no |
| `history-get-vehicle-history` | maintenance-mart (Athena: read), relocation-mart (Athena: read), rides-mart (Neptune: read) | no |
| `history-list-maintenance-orders` | maintenance-mart (Athena: read) | no |
| `history-get-maintenance-order` | maintenance-mart (Athena: read) | no |
| `history-list-relocation-orders` | relocation-mart (Athena: read), demand-mart (DynamoDB: read) | no |
| `history-get-relocation-order` | relocation-mart (Athena: read) | no |
| `history-get-incident-history` | maintenance-mart (Athena: read), fleet-mart (Aurora: read) | no |
| `history-get-incident` | maintenance-mart (Athena: read), fleet-mart (Aurora: read) | no |
| `incidents-report-incident` | — | yes |
| `maintenance-orders-list-active` | maintenance-orders (DynamoDB: read) | no |
| `maintenance-orders-create` | maintenance-orders (DynamoDB: read and write), fleet-mart (Aurora: read), maintenance-mart (Athena: read) | yes |
| `maintenance-orders-update` | maintenance-orders (DynamoDB: read and write) | yes |
| `relocation-orders-list-active` | relocation-orders (DynamoDB: read) | no |
| `relocation-orders-create` | relocation-orders (DynamoDB: read and write), demand-mart (DynamoDB: read), rides-mart (Neptune: read), fleet-mart (Aurora: read) | yes |
| `relocation-orders-update` | relocation-orders (DynamoDB: read and write) | yes |
| `acquisitions-register` | fleet-mart (Aurora: read) | yes |
| `notifications-send-notification` | users-mart (Aurora: read), user-pool (Cognito: read), push-endpoints (SNS: write) | no |
| `notifications-register-device` | user-pool (Cognito: write), push-endpoints (SNS: write) | no |
| `notifications-list-my-alerts` | — | no |
| `notifications-create-alert` | — | yes |
| `notifications-delete-alert` | — | yes |
| `analytics-get-kpis` | users-mart (Aurora: read), bookings-mart (DynamoDB: read), rides-mart (Neptune: read), fleet-mart (Aurora: read), maintenance-mart (Athena: read), relocation-mart (Athena: read), demand-mart (DynamoDB: read) | no |
| `analytics-get-demand` | demand-mart (DynamoDB: read) | no |
| `analytics-get-fleet-health` | fleet-mart (Aurora: read), maintenance-mart (Athena: read) | no |
| `analytics-get-zone-flows` | rides-mart (Neptune: read) | no |
| `analytics-get-zone-balance` | fleet-mart (Aurora: read), demand-mart (DynamoDB: read) | no |
| `analytics-get-order-summary` | maintenance-mart (Athena: read), relocation-mart (Athena: read) | no |
| `analytics-get-system-health` | metrics (CloudWatch: read), dead-letter-queues (SQS: read) | no |
| `analytics-get-vandalism-by-zone` | maintenance-mart (Athena: read), fleet-mart (Aurora: read) | no |
| `identity-on-confirmation` | user-pool (Cognito: write) | yes |
| `identity-on-profile-deactivated` | user-pool (Cognito: write) | no |
| `telemetry-authorize-device` | device-keys (Secret: read) | no |
| `telemetry-apply-rules` | fleet-mart (DynamoDB: read), rides-mart (DynamoDB: read), zone-catalog (DynamoDB: read) | yes |
| `reservations-convert-reservation` | reservations (DynamoDB: read and write), reservation-expiry (Scheduler: write) | yes |
| `reservations-expire-reservation` | reservations (DynamoDB: read and write) | yes |
| `reservations-on-ride-finished` | reservations (DynamoDB: read and write), reservation-expiry (Scheduler: write) | no |
| `reservations-compensate` | reservations (DynamoDB: read and write), fleet-mart (Aurora: read), reservation-expiry (Scheduler: write) | yes |
| `maintenance-orders-detect` | maintenance-orders (DynamoDB: read and write), fleet-mart (Aurora: read) | yes |
| `maintenance-orders-check-mileage` | maintenance-orders (DynamoDB: read and write), fleet-mart (Aurora: read), maintenance-mart (Athena: read) | yes |
| `relocation-orders-find-hotspots` | relocation-orders (DynamoDB: read and write), demand-mart (DynamoDB: read), fleet-mart (Aurora: read), rides-mart (Neptune: read), zones-mart (DynamoDB: read) | yes |
| `notifications-dispatch` | user-pool (Cognito: read), users-mart (Aurora: read), push-endpoints (SNS: write) | yes |
| `ingest-events` | datalake/raw/events/ (S3: write) | no |
| `validate-events` | datalake/raw/events/ (S3: read), datalake/trusted/events/ (S3: write), datalake/rejected/events/ (S3: write) | no |
| `curate-events` | datalake/trusted/events/ (S3: read), datalake/curated/events/ (S3: read and write), curated-events (Athena: read and write), build-fleet-mart (Lambda: write), build-bookings-mart (Lambda: write), build-demand-mart (Lambda: write), build-zones-mart (Lambda: write), build-rides-mart (Lambda: write), build-maintenance-mart (Lambda: write), build-relocation-mart (Lambda: write) | no |
| `curate-telemetry` | datalake/trusted/events/ (S3: read), datalake/curated/telemetry/ (S3: read and write), curated-telemetry (Athena: read and write) | no |
| `build-fleet-mart` | datalake/curated/events/ (S3: read), curated-events (Athena: read), fleet-mart (Aurora: read and write) | no |
| `build-bookings-mart` | datalake/curated/events/ (S3: read), curated-events (Athena: read), bookings-mart (DynamoDB: write), bookings-totals-mart (DynamoDB: write) | no |
| `build-demand-mart` | datalake/curated/events/ (S3: read), curated-events (Athena: read), demand-mart (DynamoDB: write) | no |
| `build-zones-mart` | datalake/curated/events/ (S3: read), curated-events (Athena: read), zones-mart (DynamoDB: write) | no |
| `build-rides-mart` | datalake/curated/events/ (S3: read), curated-events (Athena: read), rides-mart (Neptune: read and write) | no |
| `build-maintenance-mart` | datalake/curated/events/ (S3: read), curated-events (Athena: read), orders/maintenance/ (S3: read and write), maintenance-mart (Athena: read and write) | no |
| `build-relocation-mart` | datalake/curated/events/ (S3: read), curated-events (Athena: read), orders/relocation/ (S3: read and write), relocation-mart (Athena: read and write) | no |
| `build-profiles` | user-pool (Cognito: read), curated-profiles (S3: write) | no |
<!-- functions:permissions:end -->

### Events

<!-- functions:events:start -->
| Event | Published by | Consumed by |
| --- | --- | --- |
| `AvailabilityAlertClosed` | `notifications-delete-alert`, `notifications-dispatch` | `ingest-events` |
| `AvailabilityAlertCreated` | `notifications-create-alert` | `ingest-events` |
| `DemandHotspotDetected` | `relocation-orders-find-hotspots` | `notifications-dispatch`, `ingest-events` |
| `IncidentReported` | `incidents-report-incident` | `maintenance-orders-detect`, `notifications-dispatch`, `ingest-events` |
| `MaintenanceOrderUpdated` | `maintenance-orders-update` | `notifications-dispatch`, `ingest-events` |
| `ProfileDeactivated` | `profiles-deactivate-my-profile`, `profiles-deactivate-profile` | `identity-on-profile-deactivated`, `reservations-compensate`, `ingest-events`, `build-profiles` |
| `ProfileUpdated` | `profiles-update-my-profile` | `ingest-events`, `build-profiles` |
| `RelocationOrderCompleted` | `relocation-orders-update` | `notifications-dispatch`, `ingest-events` |
| `RelocationOrderCreated` | `relocation-orders-create`, `relocation-orders-find-hotspots` | `notifications-dispatch`, `ingest-events` |
| `RelocationOrderUpdated` | `relocation-orders-update` | `reservations-compensate`, `ingest-events` |
| `ReservationCancelled` | `reservations-cancel-reservation`, `reservations-compensate` | `notifications-dispatch`, `ingest-events` |
| `ReservationConfirmed` | `reservations-confirm-reservation`, `reservations-convert-reservation` | `ingest-events` |
| `ReservationExpired` | `reservations-expire-reservation` | `notifications-dispatch`, `ingest-events` |
| `RideFinished` | `rides-finish-ride` | `reservations-on-ride-finished`, `notifications-dispatch`, `ingest-events` |
| `RideStarted` | `rides-start-ride` | `ingest-events` |
| `TelemetryReported` | `telemetry-report-readings` | `telemetry-apply-rules`, `ingest-events` |
| `UserRegistered` | `identity-on-confirmation` | `notifications-dispatch`, `ingest-events`, `build-profiles` |
| `VehicleAnomalyDetected` | `telemetry-apply-rules` | `maintenance-orders-detect`, `notifications-dispatch`, `ingest-events` |
| `VehicleBatteryLow` | `telemetry-report-readings` | `maintenance-orders-detect`, `notifications-dispatch`, `ingest-events` |
| `VehiclePurchased` | `acquisitions-register` | `ingest-events` |
| `VehicleReserved` | `reservations-create-reservation`, `reservations-convert-reservation`, `reservations-compensate` | `notifications-dispatch`, `ingest-events` |
| `VehicleRetired` | `inventory-retire-vehicle` | `reservations-compensate`, `ingest-events` |
| `VehicleReturnedToService` | `maintenance-orders-update` | `notifications-dispatch`, `ingest-events` |
| `VehicleStatusChanged` | `availability-change-status` | `reservations-compensate`, `notifications-dispatch`, `ingest-events` |
| `VehicleWithdrawnForMaintenance` | `maintenance-orders-create`, `maintenance-orders-detect`, `maintenance-orders-check-mileage` | `reservations-compensate`, `notifications-dispatch`, `ingest-events` |
| `ZoneChanged` | `zones-upsert-zone`, `zones-delete-zone` | `ingest-events` |
<!-- functions:events:end -->
