# ADR-0003: Stateless by default; a table only where a competing action must be refused or the answer cannot wait, and conflicts between services are compensated

- **Status:** Accepted. The change of 2026-12-30 (five tables instead of three, and no fast marts) waits for the team, together with the technology of the marts
- **Date:** 2026-12-08
- **Last changed:** 2026-12-31
- **Related:** [ADR-0004](0004-cognito-for-authentication.md), [ADR-0006](0006-outbox-event-carried-in-the-item.md), [the marts](../../applications/backend/data-marts/README.md) (what each one holds and its technology)

Every service runs on Lambda and is stateless by default. Only five services own a table. **Reservations**, **Maintenance orders** and **Relocation orders** must refuse a competing action at the moment it happens, which takes a conditional write, and each guards its own race with it. **Availability** and **Rides** must answer with what is true now, and a mart, built from the data lake, arrives too late. When two services act on the same vehicle within the same second, the conflict is detected from events and fixed afterwards. The data lake holds the complete history; marts are views of it that can always be rebuilt.

## Context and problem

UrbanMove runs 15 microservices around an EventBridge bus and an S3 data lake. The first design gave about nine services their own table, several without a real need. A first correction moved all vehicle state into Availability, which broke the assignment's boundaries: Reservations must prevent double booking ("controla que un recurso no se reserve dos veces"), and Availability must not mix inventory, reservations and maintenance.

Two questions decide whether a service needs a table:

- **Must two actions never both succeed?** Two users reserving one vehicle, or two crews accepting one order. Only a conditional write can refuse the second one at that instant. A mart or the lake cannot, however fast it is: two requests in the same millisecond both read "free".
- **Can the answer wait?** Marts are built from the data lake, some minutes behind ([ADR-0009](0009-use-athena-instead-of-glue-jobs.md)). If that is recent enough, or a wrong answer can be caught and fixed afterwards, reading a mart is enough.

Events arrive a little late and in no guaranteed order, so a reservation and a maintenance withdrawal can still hit the same vehicle at the same moment, each in a different service.

## Decision drivers

- Less owned state: every table must be secured, backed up and paid for.
- Correctness under concurrency: a vehicle is never reserved or ridden by two users at once, and there are no duplicate orders.
- Service boundaries follow the assignment: no distributed transaction or shared table between services.
- The lake as the complete history: every change is an event, and every mart can be rebuilt from the lake.
- Users get a usable outcome when a conflict happens, not just an error.
- Security: personal data and device tokens stay out of events.

## Considered options

1. **A database per service.** Gives every service ownership, but most of those databases would hold copies of data that is already in events and marts.
2. **One table for all vehicle state, in Availability, as the single lock for every vehicle action.** Prevents every conflict, but mixes reservations, rides and maintenance in one service, which the assignment forbids.
3. **Fully stateless, detect and repair every conflict.** Possible, but users would hear "yes" and then "no", and the detection rules (ordering, settling time, compensation) are more code than a conditional write. The assignment also asks Reservations to *control* double booking, not repair it.
4. **A saga orchestrated by Step Functions** for every cross-service action. Coordinates them explicitly, at the cost of an orchestrator, compensation steps and more cost per reservation.
5. **Three tables, and "fast marts" for everything else that is recent.** Chosen until 2026-12-30. The fast marts (Fleet, Rides, Booking, Alerts and the zone catalog) were DynamoDB tables fed straight from the bus. They were neither the state of a service nor analysis, and ten services depended on the same Fleet table.
6. **Stateless by default; a table only where a competing action must be refused or the answer cannot wait; each owner guards its own race and conflicts between services are compensated.** Chosen.

## Decision outcome

Chosen option: 6. Three rules apply to every service:

- **Compute is always stateless.** Nothing is kept in memory between requests, apart from caches with a short TTL.
- **A mart may inform a decision only when a wrong answer is caught and fixed afterwards.** Otherwise the decision needs the service's own table.
- **Only mart builders write to marts.** Services never write to them.

Data is stored in two kinds of place, and there is no third one:

- **State:** the table of one service, shared by its Lambdas and by nobody else. If the service needs something from another one that cannot wait, it keeps its own copy from events, 1-2 seconds behind.
- **Marts** (Users, Fleet, Bookings, Rides, Maintenance, Relocation, Demand and Zones): built from the lake's curated zone. Services read the marts, never the lake.

### Where each service keeps its data

| Service | Own table | Where its data lives | Why |
| --- | --- | --- | --- |
| Reservations | DynamoDB | One item per vehicle that is reserved, being ridden or off the street | Two users reserving one vehicle: a conditional write lets only the first succeed. The item stays until the ride finishes. Vehicles off the street get theirs from events, so the same write refuses them. |
| Maintenance orders | DynamoDB | Open orders, plus one lock item per vehicle | A vehicle never gets two open orders, and two mechanics never take the same order. |
| Relocation orders | DynamoDB | Open orders | Two crews never accept the same order. |
| Availability | DynamoDB | One item per vehicle: status, zone and position, kept from events | It answers "what can be reserved now", which cannot wait for the lake. It decides only staff withdrawals; the other changes are decided by their owners, so it does not mix their work. |
| Rides | DynamoDB | Open rides, and a copy of the zones kept from events | A ride can finish before the lake knows that it started. rideId derives from reservationId, so a repeated start is the same ride. Duplicate finishes carry the same rideId and consumers keep the first. The cost is preliminary, so no money moves twice. |
| Telemetry | No | Each reading is an event, and the data lake keeps it ([ADR-0010](0010-use-sqs-instead-of-kinesis-for-telemetry.md)) | One reading is enough to know that a battery is low, and a repeated warning has the same id. |
| Inventory | No | Fleet mart | Retiring is an idempotent event. |
| Acquisitions | No | Events | vehicleId and eventId derive from the serial number, so a retry produces the same event. |
| Zones | No | Zones mart, read through a cache | Admin edits are events. Zones change rarely, so a simultaneous edit is last-write-wins and an edit may take minutes to appear. |
| Identity | No | Cognito | Credentials, sessions and roles (see ADR-0004). |
| Profiles | No | Cognito, the restricted curated/profiles table and the Users mart | See ADR-0004. |
| Notifications | No | Cognito for addresses and push endpoints | Each message is "event in, message out". Where availability alerts are kept is decided when the service is built. |
| Incidents | No | Events | Each report is an event. |
| History | No | Marts | Read-only. |
| Operational analytics | No | Marts and CloudWatch | Read-only. |

The five tables use **DynamoDB in on-demand mode**: conditional writes and transactions are built in, there is no VPC or connection pool to manage from Lambda, and an idle table costs almost nothing. Point-in-time recovery is on, and each table's change stream publishes its events through EventBridge Pipes, so an event goes out whenever its write succeeds. TTL only cleans up published event items (ADR-0006); EventBridge Scheduler handles reservation expiry on time.

### How each race is guarded

| Conflict | Guarded by | Outcome |
| --- | --- | --- |
| Two users reserve the same vehicle | Reservations: the item for that vehicleId may only be created if it does not exist | The second user gets 409, and the app asks Availability for the nearest similar vehicle |
| A user reserves a vehicle that is being ridden | Reservations: the item stays until RideFinished | 409 |
| A user reserves a vehicle that is off the street | Reservations: that vehicle already has an item, created from the event that withdrew it | 409 |
| The same ride is started or finished twice | Rides: rideId derives from reservationId | The repeat is the same ride; consumers keep the first RideFinished |
| A vehicle gets two maintenance orders, or two mechanics take one | Maintenance orders: lock item per vehicle, versioned orders | 409 or 412 for the second |
| Two crews accept the same relocation order | Relocation orders: versioned orders | 412 for the second |
| A vehicle is withdrawn, relocated or retired while reserved | Compensation in Reservations | The reservation is cancelled, a similar vehicle nearby is reserved if one is free, and the user is notified. The candidates come from the Fleet mart, and the conditional write refuses the ones that are no longer free |

Every ride starts from a reservation. "Ride now" on a free vehicle makes Rides ask Reservations to reserve, confirm and convert in one step, so the same lock covers it.

Reservations hears about every withdrawal 1-2 seconds after it happens, which avoids almost every cross-service conflict. The conditional write is the real guard; compensation handles what slips through the remaining second.

Reservation expiry uses one EventBridge Scheduler schedule per reservation, replaced on confirmation and deleted when the reservation ends. The expiry Lambda belongs to Reservations and releases the item only if it is still that reservation and has expired.

User trust (temporary restrictions on users) is out of scope for this release. If it is added later, it needs its own table, because a restriction must apply at once.

## Consequences

- Good: 5 tables for 15 services, each with one owner. Fewer stores to secure, back up and pay for.
- Good: each service owns its data and its race, as the assignment describes, and every guarantee in the API (409 on a double reservation, a duplicate order or a taken job) is backed by a conditional write.
- Good: no synchronous dependency on Availability; it can be down without stopping reservations.
- Good: the lake has every change, including order notes and assignments, so any mart can be rebuilt by replaying it.
- Good: a user hit by a conflict usually ends up with a similar vehicle instead of an error.
- Bad: the copy that a service keeps from events can be 1-2 seconds old, and a mart up to about 20 minutes old. Endpoints document which they read.
- Bad: the same fact, such as the status of a vehicle, is in more than one service. If a copy misses events, they are sent again from the DLQ or replayed from the bus, which keeps them 7 days.
- Bad: in a rare case a user sees a reservation cancelled moments after making it.
- Bad: compensation logic must be written and tested for each withdrawal event (VehicleWithdrawnForMaintenance, RelocationOrderUpdated, VehicleStatusChanged, VehicleRetired, ProfileDeactivated).
- Neutral: the queues that feed Availability, Reservations and Rides are part of the critical path, so they and their DLQs need alarms.
- Neutral: a new table changes this ADR, with its reason.

## Confirmation

- In the Terraform code, only the five services listed with a table have one.
- Every mart can be rebuilt from the lake: a test drops a mart and replays curated/.
- Code review rejects a decision taken from a mart unless its compensation is named.
- A load test sends 50 parallel reservations for one vehicle: exactly one returns 201, and the other 49 return 409.
- A test withdraws a reserved vehicle for maintenance: the reservation is cancelled, a similar one is created, and both events appear in the lake.
- A test fires confirm and expiry for the same reservation at the same moment: exactly one succeeds.
