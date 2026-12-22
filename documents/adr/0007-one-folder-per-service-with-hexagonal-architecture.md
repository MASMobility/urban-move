# ADR-0007: One folder per service under `services/`, each with a hexagonal architecture

- **Status:** Accepted
- **Date:** 2026-12-22
- **Decided by:** Ángel Sergio Reyes Guedes
- **Related:** [ADR-0002](0002-use-one-lambda-per-handler.md), [ADR-0003](0003-stateless-services-and-race-guards.md), [ADR-0006](0006-outbox-event-carried-in-the-item.md), `services/functions.json`

## Problem

Our code was split by technical layer: `services/frontend/`, `services/backend/` (all Java modules and the
registry) and `services/db/` (the data model of every service). To understand or deploy one microservice you had to
look in three folders, and `services/db/` gathered the tables of services that must never share them (ADR-0003).
The assignment asks for atomic microservices with "una API clara, una base de datos o almacenamiento propio cuando
tenga estado, despliegue independiente" (§4.1) and recommends "carpetas independientes por servicio, por ejemplo
`services/reservations`, `services/rides`" (§10). No Java code exists yet (all 94 functions are `planned`), so moving
now costs only documentation and paths.

## Alternatives

### A. Keep the split by layer (`frontend/`, `backend/`, `db/`)
- **Pros:** nothing to move; one place to see every table.
- **Cons:** a service is spread over three folders; a shared `db/` invites one service to touch another's table;
  it does not follow the folder layout §10 recommends.

### B. One folder per service, code organised in layers inside (controller, service, repository)
- **Pros:** the layout §10 recommends; familiar.
- **Cons:** the domain depends on DynamoDB and on the Lambda event types, so the rules cannot be tested without
  them, and replacing a trigger (for example a container instead of a Lambda, ADR-0002) touches the domain.

### C. One folder per service, each with a hexagonal architecture (ports and adapters)
- **Pros:** the layout §10 recommends; the domain and use cases are plain Java that is tested without AWS; each
  trigger (HTTP, SQS, Scheduler) is an input adapter and each AWS dependency (DynamoDB, EventBridge, a mart) an
  output adapter, so ADR-0002's container or Lambda choice only changes adapters; a table lives inside the
  service that owns it, as ADR-0003 requires.
- **Cons:** more packages and interfaces for small stateless services; the team must learn where each class goes.

## Decision

Option C. Each microservice is a folder `services/<service>/` (one Maven module) with the packages
`com.urbanmove.<service>.domain` (model, rules and ports), `.application` (use cases), `.adapters.in` (Lambda
handlers) and `.adapters.out` (DynamoDB, EventBridge, marts). A service's table, keys and access patterns are
documented in its own README. The data platform is one more folder (`services/data-platform/`, the lake and the
marts) and the client apps stay in `services/frontend/`. The registry stays a single file, `services/functions.json`.
Technical code shared by several services (event envelope, `eventId` deduplication, structured logs) goes into a
library `services/shared/`, created when a second service needs it; it never holds domain logic or table access.

## Consequences

- **Good:** one folder holds everything about a service; the defense can point to one folder per microservice;
  domain tests run without AWS; no shared data module.
- **Bad:** small services carry a few more files; cross-service facts (the outbox item format, the marts) live in
  `services/README.md` and `services/data-platform/README.md`, not next to each table.
- **Risks and how they are watched:** handlers outside `adapters.in` would break the pattern; every handler is
  registered in `functions.json` with its package, so a review sees it. Copy-pasted technical code across services
  is the signal to create `services/shared/`.

## Where it shows in the code

- `services/functions.json`: every `handler` is `com.urbanmove.<service>.adapters.in.<Class>Handler::handleRequest`.
- `services/<service>/`: one Maven module per microservice (created with its first handler).
- `services/reservations/README.md`, `services/maintenance-orders/README.md`, `services/relocation-orders/README.md`: each table.
- `devops/deployment/infrastructure/stack/consumers.tf`: reads `services/functions.json` and packages `services/<service>/target/<service>.jar`.
