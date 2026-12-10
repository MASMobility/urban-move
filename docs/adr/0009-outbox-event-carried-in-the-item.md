# ADR-0009: The outbox event travels in the item; the Pipe forwards it without code

- **Status:** Accepted
- **Date:** 2026-12-10
- **Decided by:** Ángel Sergio Reyes Guedes
- **Related:** [ADR-0004](0004-stateless-services-by-default.md) (tables and their Pipes), [ADR-0005](0005-race-guards-and-compensation.md) (conditional writes), [db/README.md](../../db/README.md) ("Outbox attribute"). To be proposed to the architecture repository.

## Problem

ADR-0004 says each service table publishes its events through its DynamoDB stream and EventBridge Pipes, so an
event goes out if and only if its write succeeds. It does not say how a stream record (an item image) becomes a
domain event with the envelope of `docs/contracts/events.schema.json`. A Pipe without code cannot infer the event
type from a state change, and a delete record does not say why the item was deleted (cancel, expiry or
RideFinished all release a reservation).

## Alternatives

### A. The item carries the event (`outbox` attribute)
The handler writes, in the same conditional write or transaction, `outbox = { detailType, detail }` (`detail` is
the `{metadata, data}` object as a JSON string). The Pipe filters records that carry it and forwards it as is.
- **Pros:** the code that changes the state decides the event, with all its context; no extra Lambda, registry
  entry or latency; the write and its event are atomic by construction.
- **Cons:** changes the item format; a change that publishes can never be a delete (releasing a reservation
  becomes an update); every later write must replace or `REMOVE` the outbox, or the old event is republished.

### B. Enrichment Lambda per table
The Pipe calls a Lambda (one per table) that compares the old and new images and builds the event.
- **Pros:** items keep only business data; deletes can publish.
- **Cons:** three more Java Lambdas with registry entries, tests and deployment, absent from the architecture
  contracts; the mapping from state change to event lives away from the code that makes the change, and a new
  state silently breaks it; a delete still needs a stored reason; one more invocation per batch.

### C. Do nothing: handlers call PutEvents after writing
- **Pros:** simplest code.
- **Cons:** breaks ADR-0004: a failure between the write and PutEvents loses the event or publishes one for a
  write that did not happen.

## Decision

We use A: the event travels in the item's `outbox` attribute and each table's Pipe forwards inserts and updates
that carry it, with source `urbanmove.<table>`, without code. The owner of the change is the one that knows which
event it is, and it costs no extra function.

## Consequences

- **Good:** atomic write and event with no code between them; same mechanism for the three tables; consumers
  already deduplicate on `eventId` (at-least-once delivery).
- **Bad:** each item keeps its last event (usually under 1 KB) until the next write. Reservations are released
  with `status = released` and `ttl` instead of a delete, so reserving checks
  `attribute_not_exists(vehicleId) OR status = released`. Closing a maintenance order writes the event on the
  order item and deletes the lock item in the same transaction.
- **Risks and how they are watched:** a write that forgets to replace or remove `outbox` republishes the previous
  event (same `eventId`, discarded by consumers, but noise); handler tests must assert the outbox of every write.
  Records the Pipe cannot publish go to its DLQ, which has a CloudWatch alarm on the alarms topic.

## Where it shows in the code

- `infrastructure/modules/outbox_pipe/`: the Pipe, its filter (`INSERT`/`MODIFY` with `outbox.detailType`), input
  template, DLQ and alarm.
- `infrastructure/envs/dev/main.tf`: `module "table"` and `module "outbox"` for `reservations`,
  `maintenance-orders` and `relocation-orders`.
- `db/README.md`: the `outbox` format and the conditional writes that use it.
