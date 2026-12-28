# Plan NNN: <name>

- **Status:** draft | approved
- **Spec:** documents/specs/NNN-name/spec.md

## Approach
<3-5 lines: how the spec will be met.>

## Affected layers
| Layer | What changes |
|---|---|
| applications/backend/services/<service> | |
| documents/data-model.md | |
| applications/infra-core/ | |
| applications/frontend/ | |
| documents/ | |

## Changes to `applications/backend/functions.json`
| Function | Change (add / modify / remove) | Trigger | Publishes / consumes | Data used |
|---|---|---|---|---|

## Data and events
<Tables and keys touched or created (the service that owns them). New or changed event schemas: id, timestamp, origin, type, schemaVersion, correlationId + payload fields.>

## Decisions
| Decision | Discarded alternative | Why | ADR needed? |
|---|---|---|---|

## Files
<Files to create or change, by layer.>

## Test strategy
| Layer | Test | Check command | FR covered |
|---|---|---|---|

## FR coverage
| FR | Where it is covered (plan section / task) |
|---|---|

## Risks
<AWS Academy limits, cost, cold start, idempotency, anything that can go wrong and how it is watched.>
