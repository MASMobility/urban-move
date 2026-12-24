# ADR-0006: Each event is written as its own item in the same transaction; the Pipe forwards it without code

- **Status:** Accepted
- **Date:** 2026-12-10 (last changed 2026-12-13)
- **Decided by:** Ángel Sergio Reyes Guedes (outbox forwarded by a Pipe without code); Alejandra Rodríguez (one item
  per event)
- **Related:** [ADR-0003](0003-stateless-services-and-race-guards.md) (tables, their Pipes and conditional writes),
  [applications/README.md](../../applications/README.md#outbox-items) ("Outbox items")

## Problem

ADR-0003 says each service table publishes its events through its DynamoDB stream and EventBridge Pipes, so an
event goes out if and only if its write succeeds. It does not say how a stream record (an item image) becomes a
domain event with the envelope of `documents/contracts/events.schema.json`. A Pipe without code cannot infer the event
type from a state change, and it turns each stream record into exactly one event. But some changes publish two:
"ride now" reserves and confirms (`VehicleReserved`, `ReservationConfirmed`), and the demand rule detects a hotspot
and proposes an order (`DemandHotspotDetected`, `RelocationOrderCreated`).

## Alternatives

### A. One item per event, in the same transaction
The handler writes the state change and, in the same `TransactWriteItems`, one extra item per event with
`outbox = { detailType, detail }` (`detail` is the `{metadata, data}` object as a JSON string). The Pipe filters
records that carry `outbox` and forwards them as they are. TTL deletes the event items later.
- **Pros:** a change can publish any number of events; the write and its events are atomic; a delete can publish; the
  state item never holds an old event, so nothing is published twice by mistake; no extra Lambda.
- **Cons:** a transaction costs twice the write units of a plain write, and one more item per event; events of the
  same vehicle can reach the bus in a different order.

### B. The event in an attribute of the state item (the decision until 2026-12-13)
- **Pros:** one plain write, no extra items.
- **Cons:** only one event per change; a change that publishes can never be a delete; every later write must replace
  or remove the attribute, or the old event is published again.

### C. Enrichment Lambda per table
The Pipe calls a Lambda (one per table) that compares the old and new images and builds the event.
- **Pros:** items keep only business data; deletes can publish.
- **Cons:** three more Java Lambdas with registry entries, tests and deployment; the mapping from state change to
  event lives away from the code that makes the change, and a new state silently breaks it; a delete still needs a
  stored reason; one more invocation per batch.

### D. Do nothing: handlers call PutEvents after writing
- **Pros:** simplest code.
- **Cons:** breaks ADR-0003: a failure between the write and PutEvents loses the event or publishes one for a
  write that did not happen.

## Decision

We use A. Each event is its own item in the owner's table, written in the same transaction as the change, and the
table's Pipe forwards it with source `urbanmove.<table>`, without code. The owner of the change is the one that knows
which events it causes, and it costs no extra function.

## Consequences

- **Good:** atomic write and events with no code between them; the same mechanism for the three tables; releasing a
  reservation is a delete again, so reserving only checks that the vehicle has no item.
- **Bad:** every change that publishes is a transaction (twice the write units, a small cost at this scale).
- **Bad:** when two transactions touch the same item at once, DynamoDB cancels one with `TransactionConflict`. The
  handler retries it, and answers 409 or 412 only when the reason is `ConditionalCheckFailed`.
- **Neutral:** order between events is not guaranteed. It was not before either (EventBridge and SQS do not keep it):
  consumers use `occurredAt` and the rules of [vehicle-states.md](../vehicle-states.md), and deduplicate on `eventId`.
- **Risks and how they are watched:** a handler could change the state and forget the event, so handler tests assert
  the event items of every write. Records the Pipe cannot publish go to its DLQ, which has a CloudWatch alarm on the
  alarms topic. The Pipe was only tested on AWS Emulator: check once on AWS that `detail` arrives as JSON and not as
  a quoted string, because the AWS documentation does not say it for DynamoDB streams.

## Where it shows in the code

- `applications/platform/modules/outbox_pipe/`: the Pipe, its filter (records with `outbox.detailType`), input template, DLQ
  and alarm.
- `applications/platform/modules/microservice` (ADR-0008): `module "table"` (with TTL on `ttl`) and `module "outbox"`, called by `applications/<service>/infrastructure/` for `reservations`,
  `maintenance-orders` and `relocation-orders`.
- `applications/README.md` ("Outbox items"): the format of the event items; the READMEs of `applications/reservations/`, `applications/maintenance-orders/` and `applications/relocation-orders/`: the writes that use them.
