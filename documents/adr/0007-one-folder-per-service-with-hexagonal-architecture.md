# ADR-0007: One folder per service under `applications/`, each with a hexagonal architecture

- **Status:** Accepted
- **Date:** 2026-12-22
- **Decided by:** Ángel Sergio Reyes Guedes
- **Related:** [ADR-0002](0002-use-one-lambda-per-handler.md), [ADR-0003](0003-stateless-services-and-race-guards.md), [ADR-0006](0006-outbox-event-carried-in-the-item.md), [ADR-0008](0008-per-service-terraform-composed-by-the-platform-stack.md), `applications/functions.json`

## Problem

Our code was split by technical layer: `applications/frontend/`, `applications/backend/` (all Java modules and the
registry) and `applications/db/` (the data model of every service). To understand or deploy one microservice you had to
look in three folders, and `applications/db/` gathered the tables of services that must never share them (ADR-0003).
The assignment asks for atomic microservices with "una API clara, una base de datos o almacenamiento propio cuando
tenga estado, despliegue independiente" (§4.1) and recommends "carpetas independientes por servicio, por ejemplo
`applications/reservations`, `applications/rides`" (§10). No Java code exists yet (all 94 functions are `planned`), so moving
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

Option C. Each microservice is a folder `applications/<service>/` whose `architecture/` subfolder is one Maven module, with the packages
`com.urbanmove.<service>.domain` (model, rules and ports), `.application` (use cases), `.adapters.in` (Lambda
handlers) and `.adapters.out` (DynamoDB, EventBridge, marts). A service's table, keys and access patterns are
documented in its own README. The data platform is one more folder (`applications/data-platform/`, the lake and the
marts) and the client apps stay in `applications/frontend/`. The registry stays a single file, `applications/functions.json`.
Technical code shared by several services (event envelope, `eventId` deduplication, structured logs) goes into a
library `applications/shared/`, created when a second service needs it; it never holds domain logic or table access.

## Consequences

- **Good:** one folder holds everything about a service; the defense can point to one folder per microservice;
  domain tests run without AWS; no shared data module.
- **Bad:** small services carry a few more files; cross-service facts (the outbox item format, the marts) live in
  `applications/README.md` and `applications/data-platform/README.md`, not next to each table.
- **Risks and how they are watched:** handlers outside `adapters.in` would break the pattern; every handler is
  registered in `functions.json` with its package, so a review sees it. Copy-pasted technical code across services
  is the signal to create `applications/shared/`.

## Where it shows in the code

- `applications/functions.json`: every `handler` is `com.urbanmove.<service>.adapters.in.<Class>Handler::handleRequest`.
- `applications/<service>/architecture/`: one Maven module per microservice (created with its first handler).
- `applications/reservations/README.md`, `applications/maintenance-orders/README.md`, `applications/relocation-orders/README.md`: each table.
- `applications/platform/modules/microservice` (ADR-0008): reads the service's functions from `applications/functions.json` and packages `applications/<service>/architecture/target/<service>.jar`.
