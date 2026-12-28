# ADR-0008: Each service keeps its own Terraform, composed by the platform stack

- **Status:** Accepted
- **Date:** 2026-12-24
- **Decided by:** the UrbanMove team (proposed by Ángel Sergio Reyes Guedes)
- **Related:** [ADR-0001](0001-deploy-with-terraform-on-aws-emulator-and-aws.md), [ADR-0003](0003-stateless-services-and-race-guards.md), [ADR-0006](0006-outbox-event-carried-in-the-item.md), [ADR-0007](0007-one-folder-per-service-with-hexagonal-architecture.md)

## Problem

ADR-0007 puts everything about a service in its folder, but its infrastructure (table, outbox Pipe, consumers)
lived in one shared stack, listed by hand in `tables.tf`. The statement asks for microservices with independent
deployment, and the team must deploy on AWS Academy (`LabRole`, one person's state bucket, ADR-0001) without
multiplying the work of every `apply`.

## Alternatives

### A. One shared stack with every resource (the previous layout)
- **Pros:** one place to read; nothing to wire between modules.
- **Cons:** a service's table is far from its code and README; every service edits the same files, so branches
  conflict there.

### B. Each service's Terraform as a module, composed by one platform stack
- **Pros:** the folder of a service holds its code (`architecture/`) and its resources (`infrastructure/`); still
  one state and one `apply`; the shared logic stays in one generic module, so a service only declares what is its own.
- **Cons:** one more level of modules; deployment is not independent per service yet (one state for all).

### C. One root stack and state per service
- **Pros:** truly independent deployment and blast radius per service.
- **Cons:** 16 states and `apply`s per person on AWS Academy; the bus, API and Cognito must be read through remote
  state; the CI and the bootstrap must be redone. Too much for the course deadline.

## Decision

Option B. `applications/<service>/infrastructure/` is a module that declares the service's own table and calls the
generic `applications/platform/modules/microservice` (table, outbox Pipe and the service's SQS consumers from
`functions.json`); `applications/platform/stack/services.tf` composes every service with the shared resources.

## Consequences

- **Good:** one folder per microservice also for infrastructure; a service only touches its own folder; the
  step to option C later is to turn each module into a root.
- **Bad:** services without a folder yet are composed by the generic module in the stack until their folder is
  created; each new service folder needs one `module` block in `services.tf` and its name in `services_with_own_folder`.
- **Risks and how they are watched:** moving a resource between modules recreates it; nothing was deployed when
  this changed, but a later move of a deployed resource needs a `moved` block and a `plan` with no destroy.

## Where it shows in the code

- `applications/platform/modules/microservice/`: the generic service module and its tests.
- `applications/reservations/infrastructure/`, `applications/maintenance-orders/infrastructure/`,
  `applications/relocation-orders/infrastructure/`: each table definition.
- `applications/platform/stack/services.tf`: the composition of every service.
