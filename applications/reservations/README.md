# reservations

Reserves a vehicle for a user, confirms it, and releases it when it is cancelled, expires or the ride finishes. It is
one of the three services that own a table (ADR-0003), because two users must never reserve the same vehicle. Routes,
events and permissions are in the generated tables of [applications/README.md](../README.md#functions); the outbox format
is in [Outbox items](../README.md#outbox-items).

## Table `reservations`

| Key | What the item holds |
| --- | --- |
| `vehicleId` | reservationId, userId, status (pending, active, converted), expiresAt, rideId. GSI `by-user` on userId. |

Conditional writes:

- **Reserve:** only if no item exists for the vehicle.
- **Confirm and convert:** only if the reservationId matches and the status is the expected one.
- **Release** (cancel, expire, RideFinished): delete the item, only if the reservationId matches.

Expiry is one EventBridge Scheduler schedule per reservation (ADR-0003); TTL only deletes the outbox items.

The table is declared in [`infrastructure/main.tf`](infrastructure/main.tf) (ADR-0008); `architecture/` holds the
service's Maven module, created with its first handler.

## Pending

- Exact keys and indexes, and the access-pattern table (method -> DynamoDB operation).
