# backend

Java Lambdas, one Maven module per microservice (`backend/<service>/`), one Lambda per handler (ADR-0002).
The design comes from the architecture repository: 15 microservices plus the data platform (`data-platform`:
ingest, lake validation and curation, mart builders, zone catalog and profiles snapshot). Every service is
stateless; only `reservations`, `maintenance-orders` and `relocation-orders` own a DynamoDB table (ADR-0003).
Users and roles live in Cognito (ADR-0004), and roles are the Cognito groups `users`, `staff` and `admin`.

HTTP routes, roles, mart reads and emitted events follow `docs/contracts/api.json` (`x-roles`,
`x-reads-marts`, `x-emits-events`); consumers follow `docs/contracts/events.json`. Two deliberate gaps:

- `POST /telemetry/readings` has no Lambda: it is an HTTP API integration that puts the batch on the Kinesis
  stream `telemetry`, behind the `telemetry-authorize-device` authorizer (ADR-0005). `TelemetryReported` is
  therefore published by the vehicle devices, which is why `check` warns that no function publishes it.
- `UserRegistered` is emitted by the Cognito PostConfirmation trigger (`identity-on-registration-confirmed`),
  not by `POST /identity/register/confirm`, so it is published once.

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
| GET | `/availability/fleet/{vehicleId}` | `availability-get-vehicle-availability` | availability | users, staff, admin | planned | Get a vehicle's current state. |
| PUT | `/availability/fleet/{vehicleId}/status` | `availability-change-vehicle-status` | availability | staff, admin | planned | Take a vehicle off the street without a task, or put it back. |
| GET | `/availability/zones` | `availability-list-zone-availability` | availability | users, staff, admin | planned | Free vehicles per parking zone. |
| GET | `/availability/position` | `availability-search-available-vehicles` | availability | users, staff, admin | planned | Find free vehicles within a radius of a point. |
| GET | `/telemetry/vehicles/{vehicleId}` | `telemetry-get-vehicle-telemetry` | telemetry | staff, admin | planned | Latest battery, location and kilometres of a vehicle. |
| GET | `/telemetry/vehicles/{vehicleId}/battery` | `telemetry-get-vehicle-battery` | telemetry | users, staff, admin | planned | Latest battery level of a vehicle. |
| POST | `/reservations` | `reservations-create-reservation` | reservations | users | planned | Reserve a vehicle. |
| GET | `/reservations/active` | `reservations-get-active-reservations` | reservations | users | planned | My reservations in progress. |
| POST | `/reservations/{reservationId}/confirm` | `reservations-confirm-reservation` | reservations | users | planned | Confirm a pending reservation. |
| POST | `/reservations/{reservationId}/cancel` | `reservations-cancel-reservation` | reservations | users | planned | Cancel a reservation. |
| POST | `/rides` | `rides-start-ride` | rides | users | planned | Start a ride from a reservation. |
| GET | `/rides/active` | `rides-get-active-rides` | rides | users | planned | My rides in progress. |
| POST | `/rides/{rideId}/finish` | `rides-finish-ride` | rides | users | planned | Finish a ride. |
| GET | `/history/rides` | `history-get-my-ride-history` | history | users | planned | My rides, open and finished. |
| GET | `/history/rides/{rideId}` | `history-get-ride` | history | users, admin | planned | Get an open or finished ride. |
| GET | `/history/reservations` | `history-get-my-reservation-history` | history | users | planned | My reservations, current and past. |
| GET | `/history/reservations/{reservationId}` | `history-get-reservation` | history | users, admin | planned | Get a reservation. |
| GET | `/history/users/{userId}/reservations` | `history-get-user-reservation-history` | history | admin | planned | Reservations of a specific user. |
| GET | `/history/users/{userId}/rides` | `history-get-user-ride-history` | history | admin | planned | Rides of a specific user, open and finished. |
| GET | `/history/vehicles/{vehicleId}` | `history-get-vehicle-history` | history | staff, admin | planned | Maintenance and operations timeline of a vehicle. |
| GET | `/history/maintenance` | `history-list-maintenance-orders` | history | staff, admin | planned | All maintenance orders, current and past. |
| GET | `/history/maintenance/{orderId}` | `history-get-maintenance-order` | history | staff, admin | planned | Get a maintenance order. |
| GET | `/history/relocation` | `history-list-relocation-orders` | history | staff, admin | planned | All relocation orders, current and past. |
| GET | `/history/relocation/{orderId}` | `history-get-relocation-order` | history | staff, admin | planned | Get a relocation order. |
| GET | `/history/incidents` | `history-get-incident-history` | history | staff, admin | planned | History of reported incidents. |
| GET | `/history/incidents/{incidentId}` | `history-get-incident` | history | staff, admin | planned | Get a reported incident. |
| POST | `/incidents` | `incidents-report-incident` | incidents | users, staff | planned | Report an incident with a vehicle. |
| GET | `/maintenance/active` | `maintenance-orders-list-active-maintenance-orders` | maintenance-orders | staff, admin | planned | Maintenance orders open or in progress. |
| POST | `/maintenance` | `maintenance-orders-create-maintenance-order` | maintenance-orders | staff, admin | planned | Register a repair, recharge or maintenance task and withdraw the vehicle. |
| PATCH | `/maintenance/{orderId}` | `maintenance-orders-update-maintenance-order` | maintenance-orders | staff, admin | planned | Assign, start or complete an order. |
| GET | `/relocation/active` | `relocation-orders-list-active-relocation-orders` | relocation-orders | staff, admin | planned | Relocation orders pending, assigned or in progress. |
| POST | `/relocation` | `relocation-orders-create-relocation-order` | relocation-orders | staff, admin | planned | Create a relocation order manually. |
| PATCH | `/relocation/{orderId}` | `relocation-orders-update-relocation-order` | relocation-orders | staff, admin | planned | Assign a crew, start or complete an order. |
| POST | `/acquisitions` | `acquisitions-register-acquisition` | acquisitions | admin | planned | Register purchased or otherwise incorporated vehicles. |
| POST | `/notifications` | `notifications-send-notification` | notifications | admin | planned | Send a manual notification to users. |
| POST | `/notifications/devices` | `notifications-register-push-device` | notifications | users, staff, admin | planned | Register this phone for push notifications. |
| GET | `/notifications/subscriptions` | `notifications-list-my-availability-alerts` | notifications | users | planned | List my availability alerts. |
| POST | `/notifications/subscriptions` | `notifications-create-availability-alert` | notifications | users | planned | Notify me when a vehicle becomes available in a parking zone. |
| DELETE | `/notifications/subscriptions/{subscriptionId}` | `notifications-delete-availability-alert` | notifications | users | planned | Delete an availability alert. |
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
| `identity-on-registration-confirmed` | identity | Cognito `PostConfirmation` | — | `UserRegistered` | planned | Cognito PostConfirmation trigger: adds the user to the users group and emits UserRegistered (userId only). |
| `identity-on-profile-deactivated` | identity | SQS `identity-events` | `ProfileDeactivated` | — | planned | Disables the Cognito user and signs them out of every device when the profile is deactivated. |
| `telemetry-authorize-device` | telemetry | API Gateway authorizer | — | — | planned | Lambda REQUEST authorizer for POST /telemetry/readings: checks the x-api-key header against the hashed device keys (result cached 300 s). |
| `telemetry-apply-rules` | telemetry | Kinesis `telemetry` | `TelemetryReported` | `VehicleBatteryLow`, `VehicleAnomalyDetected` | planned | Judges each reading against the previous one and the open ride; emits VehicleBatteryLow or VehicleAnomalyDetected. |
| `reservations-convert-reservation` | reservations | Direct invoke from another service | — | `VehicleReserved`, `ReservationConfirmed` | planned | Called by Rides to start a ride: active (or, for ride-now, a new reservation) becomes converted; the item stays until RideFinished. |
| `reservations-expire-reservation` | reservations | EventBridge Scheduler (one schedule per item) | — | `ReservationExpired` | planned | Invoked by the reservation's one-time schedule; releases the item only if it is still that reservation and it has expired. |
| `reservations-on-ride-finished` | reservations | SQS `reservations-ride-events` | `RideFinished` | — | planned | Deletes the vehicle item when its ride finishes, only if the reservationId matches. |
| `reservations-compensate` | reservations | SQS `reservations-compensation-events` | `VehicleWithdrawnForMaintenance`, `RelocationOrderUpdated`, `VehicleStatusChanged`, `VehicleRetired`, `ProfileDeactivated` | `ReservationCancelled`, `VehicleReserved` | planned | Cancels a reservation whose vehicle or user was withdrawn, and reserves a similar vehicle nearby if one is free. |
| `maintenance-orders-detect` | maintenance-orders | SQS `maintenance-detection-events` | `VehicleBatteryLow`, `VehicleAnomalyDetected`, `IncidentReported` | `VehicleWithdrawnForMaintenance` | planned | Opens a recharge or repair order from telemetry rules and incidents, at most one open order per vehicle. |
| `maintenance-orders-detect-mileage` | maintenance-orders | Scheduled `rate(1 hour)` | — | `VehicleWithdrawnForMaintenance` | planned | Opens scheduled-maintenance orders for vehicles past the kilometre threshold since their last maintenance. |
| `relocation-orders-detect-hotspots` | relocation-orders | Scheduled `rate(15 minutes)` | — | `DemandHotspotDetected`, `RelocationOrderCreated` | planned | Compares free vehicles with each parking zone's capacity and expected demand; emits DemandHotspotDetected and proposes orders. |
| `notifications-dispatch` | notifications | SQS `notifications-events` | `UserRegistered`, `VehicleStatusChanged`, `VehicleBatteryLow`, `VehicleAnomalyDetected`, `VehicleReserved`, `ReservationCancelled`, `ReservationExpired`, `RideFinished`, `IncidentReported`, `VehicleWithdrawnForMaintenance`, `MaintenanceOrderUpdated`, `VehicleReturnedToService`, `DemandHotspotDetected`, `RelocationOrderCreated`, `RelocationOrderCompleted` | `AvailabilityAlertClosed` | planned | Turns domain events into messages for users, staff and operations; closes availability alerts when a vehicle frees up. |
| `data-platform-ingest` | data-platform | SQS `ingest-events` | `UserRegistered`, `ProfileUpdated`, `ProfileDeactivated`, `ZoneChanged`, `VehiclePurchased`, `VehicleRetired`, `VehicleStatusChanged`, `VehicleBatteryLow`, `VehicleAnomalyDetected`, `VehicleReserved`, `ReservationConfirmed`, `ReservationCancelled`, `ReservationExpired`, `RideStarted`, `RideFinished`, `IncidentReported`, `VehicleWithdrawnForMaintenance`, `MaintenanceOrderUpdated`, `VehicleReturnedToService`, `DemandHotspotDetected`, `RelocationOrderCreated`, `RelocationOrderUpdated`, `RelocationOrderCompleted`, `AvailabilityAlertCreated`, `AvailabilityAlertClosed` | — | planned | Writes every bus event in batches to raw/, partitioned by date and event type, and registers the partitions in Glue. |
| `data-platform-validate-to-trusted` | data-platform | S3 `datalake/raw/` | — | — | planned | Validates new raw/ objects against events.schema.json; valid events go to trusted/, invalid ones are set aside. |
| `data-platform-curate` | data-platform | S3 `datalake/trusted/` | — | — | planned | Writes trusted/ events as Parquet by domain under curated/ and registers them in the Glue catalog. |
| `data-platform-build-analytical-marts` | data-platform | Scheduled `rate(5 minutes)` | — | — | planned | Refreshes the Users, Maintenance, Operations and Demand marts with Athena queries over curated/. |
| `data-platform-build-fleet-mart` | data-platform | SQS `fleet-mart-events` | `VehiclePurchased`, `VehicleRetired`, `VehicleStatusChanged`, `VehicleReserved`, `ReservationCancelled`, `ReservationExpired`, `RideStarted`, `RideFinished`, `VehicleWithdrawnForMaintenance`, `MaintenanceOrderUpdated`, `VehicleReturnedToService`, `RelocationOrderUpdated`, `RelocationOrderCompleted` | — | planned | Idempotent upserts of vehicle status, zone, asset record and order state into the Fleet mart. |
| `data-platform-build-fleet-mart-telemetry` | data-platform | Kinesis `telemetry` | `TelemetryReported` | — | planned | Keeps the latest location, battery and odometer of each vehicle in the Fleet mart. |
| `data-platform-build-rides-mart` | data-platform | SQS `rides-mart-events` | `RideStarted`, `RideFinished` | — | planned | Idempotent upserts of rides into the Rides mart. |
| `data-platform-build-booking-mart` | data-platform | SQS `booking-mart-events` | `VehicleReserved`, `ReservationConfirmed`, `ReservationCancelled`, `ReservationExpired` | — | planned | Idempotent upserts of reservations into the Booking mart. |
| `data-platform-build-alerts-mart` | data-platform | SQS `alerts-mart-events` | `AvailabilityAlertCreated`, `AvailabilityAlertClosed` | — | planned | Idempotent upserts of availability alerts into the Alerts mart. |
| `data-platform-build-zone-catalog` | data-platform | SQS `zone-catalog-events` | `ZoneChanged` | — | planned | Idempotent upserts of each zone into the zone catalog; ignores versions older than the stored one. |
| `data-platform-build-profiles-snapshot` | data-platform | SQS `profiles-snapshot-events` | `UserRegistered`, `ProfileUpdated`, `ProfileDeactivated` | — | planned | Rewrites the restricted curated/profiles table from Cognito (own prefix and KMS key). |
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
| `profiles-get-my-profile` | users-mart (Athena: read), user-pool (Cognito: read) | no |
| `profiles-update-my-profile` | user-pool (Cognito: write) | yes |
| `profiles-deactivate-my-profile` | user-pool (Cognito: write) | yes |
| `profiles-get-profile` | users-mart (Athena: read), user-pool (Cognito: read) | no |
| `profiles-deactivate-profile` | users-mart (Athena: read), user-pool (Cognito: write) | yes |
| `zones-list-zones` | zone-catalog (DynamoDB: read) | no |
| `zones-lookup-position` | zone-catalog (DynamoDB: read) | no |
| `zones-get-zone` | zone-catalog (DynamoDB: read) | no |
| `zones-upsert-zone` | zone-catalog (DynamoDB: read) | yes |
| `zones-delete-zone` | zone-catalog (DynamoDB: read) | yes |
| `inventory-list-vehicles` | fleet-mart (DynamoDB: read) | no |
| `inventory-get-vehicle` | fleet-mart (DynamoDB: read) | no |
| `inventory-retire-vehicle` | fleet-mart (DynamoDB: read) | yes |
| `availability-list-fleet-state` | fleet-mart (DynamoDB: read), maintenance-mart (Athena: read) | no |
| `availability-get-vehicle-availability` | fleet-mart (DynamoDB: read) | no |
| `availability-change-vehicle-status` | fleet-mart (DynamoDB: read) | yes |
| `availability-list-zone-availability` | fleet-mart (DynamoDB: read) | no |
| `availability-search-available-vehicles` | fleet-mart (DynamoDB: read), demand-mart (Athena: read) | no |
| `telemetry-get-vehicle-telemetry` | fleet-mart (DynamoDB: read) | no |
| `telemetry-get-vehicle-battery` | fleet-mart (DynamoDB: read) | no |
| `reservations-create-reservation` | reservations (DynamoDB: read and write), fleet-mart (DynamoDB: read), reservation-expiry (Scheduler: write) | yes |
| `reservations-get-active-reservations` | reservations (DynamoDB: read) | no |
| `reservations-confirm-reservation` | reservations (DynamoDB: read and write), reservation-expiry (Scheduler: write) | yes |
| `reservations-cancel-reservation` | reservations (DynamoDB: read and write), reservation-expiry (Scheduler: write) | yes |
| `rides-start-ride` | fleet-mart (DynamoDB: read), reservations-convert-reservation (Lambda: write) | yes |
| `rides-get-active-rides` | rides-mart (DynamoDB: read) | no |
| `rides-finish-ride` | rides-mart (DynamoDB: read), fleet-mart (DynamoDB: read), zone-catalog (DynamoDB: read) | yes |
| `history-get-my-ride-history` | rides-mart (DynamoDB: read), users-mart (Athena: read) | no |
| `history-get-ride` | rides-mart (DynamoDB: read) | no |
| `history-get-my-reservation-history` | booking-mart (DynamoDB: read) | no |
| `history-get-reservation` | booking-mart (DynamoDB: read) | no |
| `history-get-user-reservation-history` | booking-mart (DynamoDB: read) | no |
| `history-get-user-ride-history` | rides-mart (DynamoDB: read), users-mart (Athena: read) | no |
| `history-get-vehicle-history` | maintenance-mart (Athena: read), operations-mart (Athena: read), rides-mart (DynamoDB: read) | no |
| `history-list-maintenance-orders` | maintenance-mart (Athena: read) | no |
| `history-get-maintenance-order` | maintenance-mart (Athena: read) | no |
| `history-list-relocation-orders` | operations-mart (Athena: read), demand-mart (Athena: read) | no |
| `history-get-relocation-order` | operations-mart (Athena: read) | no |
| `history-get-incident-history` | maintenance-mart (Athena: read), fleet-mart (DynamoDB: read) | no |
| `history-get-incident` | maintenance-mart (Athena: read), fleet-mart (DynamoDB: read) | no |
| `incidents-report-incident` | — | yes |
| `maintenance-orders-list-active-maintenance-orders` | maintenance-orders (DynamoDB: read) | no |
| `maintenance-orders-create-maintenance-order` | maintenance-orders (DynamoDB: read and write), fleet-mart (DynamoDB: read), maintenance-mart (Athena: read) | yes |
| `maintenance-orders-update-maintenance-order` | maintenance-orders (DynamoDB: read and write) | yes |
| `relocation-orders-list-active-relocation-orders` | relocation-orders (DynamoDB: read) | no |
| `relocation-orders-create-relocation-order` | relocation-orders (DynamoDB: read and write), demand-mart (Athena: read), rides-mart (DynamoDB: read), fleet-mart (DynamoDB: read) | yes |
| `relocation-orders-update-relocation-order` | relocation-orders (DynamoDB: read and write) | yes |
| `acquisitions-register-acquisition` | fleet-mart (DynamoDB: read) | yes |
| `notifications-send-notification` | users-mart (Athena: read), user-pool (Cognito: read), push-endpoints (SNS: write) | no |
| `notifications-register-push-device` | user-pool (Cognito: write), push-endpoints (SNS: write) | no |
| `notifications-list-my-availability-alerts` | alerts-mart (DynamoDB: read) | no |
| `notifications-create-availability-alert` | — | yes |
| `notifications-delete-availability-alert` | alerts-mart (DynamoDB: read) | yes |
| `analytics-get-kpis` | users-mart (Athena: read), booking-mart (DynamoDB: read), rides-mart (DynamoDB: read), fleet-mart (DynamoDB: read), maintenance-mart (Athena: read), operations-mart (Athena: read), demand-mart (Athena: read) | no |
| `analytics-get-demand` | demand-mart (Athena: read) | no |
| `analytics-get-fleet-health` | fleet-mart (DynamoDB: read), maintenance-mart (Athena: read) | no |
| `analytics-get-zone-flows` | rides-mart (DynamoDB: read) | no |
| `analytics-get-zone-balance` | fleet-mart (DynamoDB: read), demand-mart (Athena: read) | no |
| `analytics-get-order-summary` | maintenance-mart (Athena: read), operations-mart (Athena: read) | no |
| `analytics-get-system-health` | metrics (CloudWatch: read), dead-letter-queues (SQS: read) | no |
| `analytics-get-vandalism-by-zone` | maintenance-mart (Athena: read), fleet-mart (DynamoDB: read) | no |
| `identity-on-registration-confirmed` | user-pool (Cognito: write) | yes |
| `identity-on-profile-deactivated` | user-pool (Cognito: write) | no |
| `telemetry-authorize-device` | device-keys (Secret: read) | no |
| `telemetry-apply-rules` | fleet-mart (DynamoDB: read), rides-mart (DynamoDB: read), zone-catalog (DynamoDB: read) | yes |
| `reservations-convert-reservation` | reservations (DynamoDB: read and write), fleet-mart (DynamoDB: read), reservation-expiry (Scheduler: write) | yes |
| `reservations-expire-reservation` | reservations (DynamoDB: read and write) | yes |
| `reservations-on-ride-finished` | reservations (DynamoDB: read and write), reservation-expiry (Scheduler: write) | no |
| `reservations-compensate` | reservations (DynamoDB: read and write), fleet-mart (DynamoDB: read), reservation-expiry (Scheduler: write) | yes |
| `maintenance-orders-detect` | maintenance-orders (DynamoDB: read and write), fleet-mart (DynamoDB: read) | yes |
| `maintenance-orders-detect-mileage` | maintenance-orders (DynamoDB: read and write), fleet-mart (DynamoDB: read), maintenance-mart (Athena: read) | yes |
| `relocation-orders-detect-hotspots` | relocation-orders (DynamoDB: read and write), demand-mart (Athena: read), fleet-mart (DynamoDB: read), rides-mart (DynamoDB: read), zone-catalog (DynamoDB: read) | yes |
| `notifications-dispatch` | user-pool (Cognito: read), alerts-mart (DynamoDB: read), users-mart (Athena: read), push-endpoints (SNS: write) | yes |
| `data-platform-ingest` | datalake (S3: write) | no |
| `data-platform-validate-to-trusted` | datalake (S3: read and write) | no |
| `data-platform-curate` | datalake (S3: read and write) | no |
| `data-platform-build-analytical-marts` | datalake (S3: read and write), users-mart (Athena: read and write), maintenance-mart (Athena: read and write), operations-mart (Athena: read and write), demand-mart (Athena: read and write) | no |
| `data-platform-build-fleet-mart` | fleet-mart (DynamoDB: read and write) | no |
| `data-platform-build-fleet-mart-telemetry` | fleet-mart (DynamoDB: read and write) | no |
| `data-platform-build-rides-mart` | rides-mart (DynamoDB: read and write) | no |
| `data-platform-build-booking-mart` | booking-mart (DynamoDB: read and write) | no |
| `data-platform-build-alerts-mart` | alerts-mart (DynamoDB: read and write) | no |
| `data-platform-build-zone-catalog` | zone-catalog (DynamoDB: read and write) | no |
| `data-platform-build-profiles-snapshot` | user-pool (Cognito: read), curated-profiles (S3: write) | no |
<!-- functions:permissions:end -->

### Events

<!-- functions:events:start -->
| Event | Published by | Consumed by |
| --- | --- | --- |
| `AvailabilityAlertClosed` | `notifications-delete-availability-alert`, `notifications-dispatch` | `data-platform-ingest`, `data-platform-build-alerts-mart` |
| `AvailabilityAlertCreated` | `notifications-create-availability-alert` | `data-platform-ingest`, `data-platform-build-alerts-mart` |
| `DemandHotspotDetected` | `relocation-orders-detect-hotspots` | `notifications-dispatch`, `data-platform-ingest` |
| `IncidentReported` | `incidents-report-incident` | `maintenance-orders-detect`, `notifications-dispatch`, `data-platform-ingest` |
| `MaintenanceOrderUpdated` | `maintenance-orders-update-maintenance-order` | `notifications-dispatch`, `data-platform-ingest`, `data-platform-build-fleet-mart` |
| `ProfileDeactivated` | `profiles-deactivate-my-profile`, `profiles-deactivate-profile` | `identity-on-profile-deactivated`, `reservations-compensate`, `data-platform-ingest`, `data-platform-build-profiles-snapshot` |
| `ProfileUpdated` | `profiles-update-my-profile` | `data-platform-ingest`, `data-platform-build-profiles-snapshot` |
| `RelocationOrderCompleted` | `relocation-orders-update-relocation-order` | `notifications-dispatch`, `data-platform-ingest`, `data-platform-build-fleet-mart` |
| `RelocationOrderCreated` | `relocation-orders-create-relocation-order`, `relocation-orders-detect-hotspots` | `notifications-dispatch`, `data-platform-ingest` |
| `RelocationOrderUpdated` | `relocation-orders-update-relocation-order` | `reservations-compensate`, `data-platform-ingest`, `data-platform-build-fleet-mart` |
| `ReservationCancelled` | `reservations-cancel-reservation`, `reservations-compensate` | `notifications-dispatch`, `data-platform-ingest`, `data-platform-build-fleet-mart`, `data-platform-build-booking-mart` |
| `ReservationConfirmed` | `reservations-confirm-reservation`, `reservations-convert-reservation` | `data-platform-ingest`, `data-platform-build-booking-mart` |
| `ReservationExpired` | `reservations-expire-reservation` | `notifications-dispatch`, `data-platform-ingest`, `data-platform-build-fleet-mart`, `data-platform-build-booking-mart` |
| `RideFinished` | `rides-finish-ride` | `reservations-on-ride-finished`, `notifications-dispatch`, `data-platform-ingest`, `data-platform-build-fleet-mart`, `data-platform-build-rides-mart` |
| `RideStarted` | `rides-start-ride` | `data-platform-ingest`, `data-platform-build-fleet-mart`, `data-platform-build-rides-mart` |
| `TelemetryReported` | — | `telemetry-apply-rules`, `data-platform-build-fleet-mart-telemetry` |
| `UserRegistered` | `identity-on-registration-confirmed` | `notifications-dispatch`, `data-platform-ingest`, `data-platform-build-profiles-snapshot` |
| `VehicleAnomalyDetected` | `telemetry-apply-rules` | `maintenance-orders-detect`, `notifications-dispatch`, `data-platform-ingest` |
| `VehicleBatteryLow` | `telemetry-apply-rules` | `maintenance-orders-detect`, `notifications-dispatch`, `data-platform-ingest` |
| `VehiclePurchased` | `acquisitions-register-acquisition` | `data-platform-ingest`, `data-platform-build-fleet-mart` |
| `VehicleReserved` | `reservations-create-reservation`, `reservations-convert-reservation`, `reservations-compensate` | `notifications-dispatch`, `data-platform-ingest`, `data-platform-build-fleet-mart`, `data-platform-build-booking-mart` |
| `VehicleRetired` | `inventory-retire-vehicle` | `reservations-compensate`, `data-platform-ingest`, `data-platform-build-fleet-mart` |
| `VehicleReturnedToService` | `maintenance-orders-update-maintenance-order` | `notifications-dispatch`, `data-platform-ingest`, `data-platform-build-fleet-mart` |
| `VehicleStatusChanged` | `availability-change-vehicle-status` | `reservations-compensate`, `notifications-dispatch`, `data-platform-ingest`, `data-platform-build-fleet-mart` |
| `VehicleWithdrawnForMaintenance` | `maintenance-orders-create-maintenance-order`, `maintenance-orders-detect`, `maintenance-orders-detect-mileage` | `reservations-compensate`, `notifications-dispatch`, `data-platform-ingest`, `data-platform-build-fleet-mart` |
| `ZoneChanged` | `zones-upsert-zone`, `zones-delete-zone` | `data-platform-ingest`, `data-platform-build-zone-catalog` |
<!-- functions:events:end -->
