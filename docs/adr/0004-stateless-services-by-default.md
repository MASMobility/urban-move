# ADR-0004: Stateless services by default; a table only where a competing action must be refused

- **Status:** Accepted
- **Date:** 2026-12-08
- **Related:** [ADR-0005](0005-race-guards-and-compensation.md), [ADR-0006](0006-cognito-for-authentication.md)

Every service runs on Lambda and is stateless by default. Only three services own a table: **Reservations**, **Maintenance orders** and **Relocation orders**. Each of them must refuse a competing action at the moment it happens, which takes a conditional write. The data lake holds the complete history; marts are views of it that can always be rebuilt.

## Context and problem

UrbanMove runs 15 microservices around an EventBridge bus and an S3 data lake. The first design gave about nine services their own table, several without a real need. A first correction moved all vehicle state into Availability, which broke the assignment's boundaries: Reservations must prevent double booking, and Availability must not mix inventory, reservations and maintenance.

Two questions decide whether a service needs a table:

- **Must two actions never both succeed?** Two users reserving one vehicle, or two crews accepting one order. Only a conditional write can refuse the second one at that instant. A mart or the lake cannot, however fast it is: two requests in the same millisecond both read "free".
- **Must the answer be correct this instant?** If a wrong answer can be caught and fixed afterwards, reading a mart is enough.

## Decision drivers

- Less owned state: every table must be secured, backed up and paid for.
- Correctness under concurrency: no double booking, no duplicate orders.
- The lake as the complete history: every change is an event, and every mart can be rebuilt from the lake.
- Security: personal data and device tokens stay out of events.

## Considered options

1. **A database per service.** Gives every service ownership, but most of those databases would hold copies of data that is already in events and marts.
2. **One table for all vehicle state, in Availability.** Every race in one place, but it mixes reservations, rides and maintenance, which the assignment forbids.
3. **Fully stateless, detect and repair every conflict.** Possible, but users would hear "yes" and then "no", and the detection rules (ordering, settling time, compensation) are more code than a conditional write. The assignment also asks Reservations to *control* double booking, not repair it.
4. **Stateless by default; a table only where a competing action must be refused.** Chosen.

## Decision outcome

Chosen option: 4. Three rules apply to every service:

- **Compute is always stateless.** Nothing is kept in memory between requests, apart from caches with a short TTL.
- **A mart may inform a decision only when a wrong answer is caught and fixed afterwards** (see ADR-0005). Otherwise the decision needs a conditional write.
- **Only mart builders write to marts.** Services never write to them.

There are two kinds of mart:

- **Fast marts** (Fleet, Rides, Booking, Alerts, plus the zone catalog) are built straight from the bus through SQS, 1-2 seconds behind events.
- **Analytical marts** (Users, Maintenance, Operations, Demand) are built from the lake's curated zone, minutes behind.

| Service | Own table | Where its data lives | Why |
| --- | --- | --- | --- |
| Reservations | DynamoDB | One item per vehicle that is reserved or being ridden | Two users reserving one vehicle: a conditional write lets only the first succeed. The item stays until the ride finishes. |
| Maintenance orders | DynamoDB | Open orders, plus one lock item per vehicle | A vehicle never gets two open orders, and two mechanics never take the same order. |
| Relocation orders | DynamoDB | Open orders | Two crews never accept the same order. |
| Availability | No | Fleet mart (fast) | It answers "what can be reserved now" and locks nothing. Staff withdrawals are events. |
| Rides | No | Rides and Fleet marts (fast) | rideId derives from reservationId, so a repeated start is the same ride. Duplicate finishes carry the same rideId and consumers keep the first. The cost is preliminary, so no money moves twice. |
| Telemetry | No | Kinesis to S3; latest values in the Fleet mart | Each reading is judged on its own, with the previous reading and the open ride read from fast marts. |
| Inventory | No | Fleet mart | Retiring is an idempotent event. |
| Acquisitions | No | Events | vehicleId and eventId derive from the serial number, so a retry produces the same event. |
| Zones | No | Zone catalog in curated/zones (S3), read through a cache | Admin edits are events. Zones change rarely, so a simultaneous edit is last-write-wins. |
| Identity | No | Cognito | Credentials, sessions and roles (see ADR-0006). |
| Profiles | No | Cognito, and the restricted curated/profiles table | See ADR-0006. |
| Notifications | No | Cognito for addresses and push endpoints; Alerts mart | Availability alerts are events. Each message is "event in, message out". |
| Incidents | No | Events | Each report is an event. |
| History | No | Marts | Read-only. |
| Operational analytics | No | Marts and CloudWatch | Read-only. |

The three tables use **DynamoDB in on-demand mode**: conditional writes and transactions are built in, there is no VPC or connection pool to manage from Lambda (unlike RDS or Aurora, which would need RDS Proxy), and an idle table costs almost nothing. Point-in-time recovery is on, and each table's change stream publishes its events through EventBridge Pipes, so an event goes out whenever its write succeeds. TTL is only a cleanup safety net; EventBridge Scheduler handles reservation expiry on time.

User trust (temporary restrictions on users) is out of scope for this release. If it is added later, it needs its own table, because a restriction must apply at once.

## Consequences

- Good: 3 tables for 15 services. Fewer stores to secure, back up and pay for.
- Good: the lake has every change, including order notes and assignments, so any mart can be rebuilt by replaying it.
- Good: every guarantee in the API (409 on a double reservation, a duplicate order or a taken job) is backed by a conditional write.
- Bad: views from fast marts can be 1-2 seconds old, and those from analytical marts a few minutes old. Endpoints document which they read.
- Bad: a rare conflict between services can slip through and must be fixed afterwards (ADR-0005).
- Neutral: a new table needs an amendment to this ADR, with its reason.

## Confirmation

- In the Terraform code, only the three services listed with a table have one.
- Every mart can be rebuilt from the lake: a test drops a mart and replays curated/.
- Code review rejects a decision taken from a mart unless its compensation is named.