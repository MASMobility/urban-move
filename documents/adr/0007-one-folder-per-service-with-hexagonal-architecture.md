# ADR-0007: One folder per service under `applications/backend/services/`, each with a hexagonal architecture

- **Status:** Accepted
- **Date:** 2026-12-22
- **Last changed:** 2027-01-01 (handlers can be grouped inside `adapters.in`)
- **Decided by:** Ángel Sergio Reyes Guedes
- **Related:** [ADR-0002](0002-use-one-lambda-per-handler.md), [ADR-0003](0003-stateless-services-and-race-guards.md), [ADR-0006](0006-outbox-event-carried-in-the-item.md), [ADR-0008](0008-give-each-component-its-own-terraform.md), `applications/backend/functions.json`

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

Option C. Each microservice is a folder `applications/backend/services/<service>/`: `architecture/` is one Maven module,
`infra/` its Terraform (ADR-0008) and `integration-tests/` checks both together. The packages are
`com.urbanmove.<service>.domain` (model and rules), `.ports` (in and out), `.application` (use cases), `.adapters.in`
(Lambda handlers), `.adapters.out` (DynamoDB, EventBridge, marts) and `.configuration` (chooses the adapters). Tables, keys
and access patterns are documented in `documents/data-model.md`. The data lake and the marts have their own folders
(`applications/backend/data-lake/` and `applications/backend/data-marts/`), what every component shares is in
`applications/infra-core/`, and the client apps stay in `applications/frontend/`. The registry stays a single file,
`applications/backend/functions.json`. Technical code shared by several components goes into the library
`applications/backend/shared/`; it never holds domain logic or table access.

A service with many handlers can group them by topic in one level of packages inside `.adapters.in`, as Identity does with
`registration`, `session`, `mfa` and `account`. It is still one Maven module and one jar, because the handlers share almost
all their code. What several groups use stays in `.adapters.in`.

## Consequences

- **Good:** one folder holds everything about a service; the defense can point to one folder per microservice;
  domain tests run without AWS; no shared data module.
- **Bad:** small services carry a few more files; cross-service facts (the outbox item format, the marts) live in
  `documents/data-model.md`, not next to each service.
- **Risks and how they are watched:** handlers outside `adapters.in` would break the pattern; every handler is
  registered in `functions.json` with its package, and `HexagonalStructureTest` fails if a class is outside its layer.
  Copy-pasted technical code across services is the signal to move it to `applications/backend/shared/`.

## Where it shows in the code

- `applications/backend/functions.json`: every `handler` of a service is `com.urbanmove.<service>.adapters.in.<Class>Handler::handleRequest`, with the group before the class if it has one.
- `applications/backend/services/<service>/architecture/`: one Maven module per microservice (created with its first handler).
- `applications/backend/quality-checks/`: `HexagonalStructureTest` checks the layers of the whole backend.
- `documents/data-model.md`: each table and its owner.
- `applications/infra-core/modules/registry_functions/` (ADR-0008): reads the functions of a component from `functions.json` and uploads its jar.
