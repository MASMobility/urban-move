# maintenance-orders

Opens, assigns, updates and closes maintenance orders. It owns a table (ADR-0003) because a vehicle must never have
two open orders and two technicians must not overwrite each other's update. Routes, events and permissions are in the
generated tables of [applications/README.md](../README.md#functions); the outbox format is in
[Outbox items](../README.md#outbox-items).

## Table `maintenance-orders`

| Key | What the item holds |
| --- | --- |
| `orderId`, plus lock items `VEHICLE#<id>` | type, reason, status (open, in_progress, ready, completed, cancelled), assignedTo, notes, version. GSI `by-status` on status (sparse: lock items have none). |

Conditional writes:

- **Open:** one transaction writes the order and the vehicle lock, only if the lock does not exist.
- **Update:** only if the version matches (If-Match).
- **Close:** update the order and delete the lock in one transaction.

The table is declared in [`infrastructure/main.tf`](infrastructure/main.tf) (ADR-0008); `architecture/` holds the
service's Maven module, created with its first handler.

## Pending

- Exact keys and indexes, and the access-pattern table (method -> DynamoDB operation).
