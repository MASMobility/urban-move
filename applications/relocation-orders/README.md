# relocation-orders

Proposes and tracks orders to move vehicles between zones; crews accept, start and complete them. It owns a table
(ADR-0003) because two crews must not take the same order. Routes, events and permissions are in the generated tables
of [applications/README.md](../README.md#functions); the outbox format is in [Outbox items](../README.md#outbox-items).

## Table `relocation-orders`

| Key | What the item holds |
| --- | --- |
| `orderId` | zones, vehicleIds, status, source, assignedCrew, version. GSI `by-status` on status: active orders are one `Query` per active status. |

Conditional writes:

- **Accept, start, complete:** only if the version matches (If-Match).

Every 15 minutes `relocation-orders-find-hotspots` compares free vehicles with each parking zone's capacity and
expected demand (Demand mart), emits `DemandHotspotDetected` and proposes orders. A wrong proposal is harmless: a crew
reviews and accepts it with a versioned write.

The table is declared in [`infrastructure/main.tf`](infrastructure/main.tf) (ADR-0008); `architecture/` holds the
service's Maven module, created with its first handler.

## Pending

- Exact keys and indexes, and the access-pattern table (method -> DynamoDB operation).
