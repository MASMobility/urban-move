# ADR-0005: Each race is guarded by the service that owns it; cross-service conflicts are fixed by compensation

- **Status:** Accepted
- **Date:** 2026-12-08
- **Related:** [ADR-0004](0004-stateless-services-by-default.md)

Reservations alone decides who takes a vehicle, with a conditional write keyed by vehicleId. Maintenance orders and Relocation orders guard their own orders the same way. Availability is a fast mart that answers "what can be reserved now" and locks nothing. When two services act on the same vehicle within the same second, the conflict is detected from events and fixed afterwards.

## Context and problem

The assignment gives Reservations the duty to stop a vehicle being reserved twice ("controla que un recurso no se reserve dos veces"), and tells Availability not to mix inventory, reservations and maintenance. Events arrive a little late and in no guaranteed order, so a reservation and a maintenance withdrawal can hit the same vehicle at the same moment. A single lock for every vehicle action would prevent that, but it would put reservations, rides and maintenance in one service.

## Decision drivers

- A vehicle is never reserved or ridden by two users at once.
- Service boundaries follow the assignment: Reservations, Availability and Maintenance orders stay separate.
- No distributed transaction or shared table between services.
- Users get a usable outcome when a conflict happens, not just an error.

## Considered options

1. **Availability as the single lock for every vehicle action.** Prevents every conflict, but mixes reservations, rides and maintenance in one service.
2. **A saga orchestrated by Step Functions.** Coordinates each cross-service action, at the cost of an orchestrator, compensation steps and more cost per reservation.
3. **Each owner guards its own race; conflicts between services are compensated.** Chosen.

## Decision outcome

Chosen option: 3.

| Conflict | Guarded by | Outcome |
| --- | --- | --- |
| Two users reserve the same vehicle | Reservations: the item for that vehicleId may only be created if it does not exist | The second user gets 409, and the app offers the nearest similar vehicle |
| A user reserves a vehicle that is being ridden | Reservations: the item stays until RideFinished | 409 |
| The same ride is started or finished twice | Rides: rideId derives from reservationId | The repeat is the same ride; consumers keep the first RideFinished |
| A vehicle gets two maintenance orders, or two mechanics take one | Maintenance orders: lock item per vehicle, versioned orders | 409 or 412 for the second |
| Two crews accept the same relocation order | Relocation orders: versioned orders | 412 for the second |
| A vehicle is withdrawn, relocated, removed or retired while reserved | Compensation in Reservations | The reservation is cancelled, a similar vehicle nearby is reserved if one is free, and the user is notified |

Every ride starts from a reservation. "Ride now" on a free vehicle makes Rides ask Reservations to reserve, confirm and convert in one step, so the same lock covers it.

Before writing, each service checks the Fleet mart (1-2 seconds behind), which avoids almost every cross-service conflict. The conditional write is the real guard; compensation handles what slips through the remaining second.

Reservation expiry uses one EventBridge Scheduler schedule per reservation, replaced on confirmation and deleted when the reservation ends. The expiry Lambda belongs to Reservations and releases the item only if it is still that reservation and has expired.

## Consequences

- Good: each service owns its data and its race, as the assignment describes.
- Good: no synchronous dependency on Availability; it can be down without stopping reservations.
- Good: a user hit by a conflict usually ends up with a similar vehicle instead of an error.
- Bad: in a rare case a user sees a reservation cancelled moments after making it.
- Bad: compensation logic must be written and tested for each withdrawal event (VehicleWithdrawnForMaintenance, RelocationOrderUpdated, VehicleStatusChanged, VehicleRetired, ProfileDeactivated).
- Neutral: the fast mart builders become part of the critical path for good user experience, so their queues and DLQs need alarms.

## Confirmation

- A load test sends 50 parallel reservations for one vehicle: exactly one returns 201, and the other 49 return 409.
- A test withdraws a reserved vehicle for maintenance: the reservation is cancelled, a similar one is created, and both events appear in the lake.
- A test fires confirm and expiry for the same reservation at the same moment: exactly one succeeds.