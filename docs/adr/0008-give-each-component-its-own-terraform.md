# ADR-0008: Each microservice and the data lake have their own Terraform and their own state

- **Status:** Proposed (already in the code, waiting for the team to agree)
- **Date:** 2026-12-28
- **Decided by:** Alejandra Rodríguez (proposal)
- **Related:** [ADR-0001](0001-deploy-with-terraform-on-aws-emulator-and-aws.md) (one copy and one state bucket per
  person), [ADR-0003](0003-stateless-services-and-race-guards.md) (who owns a table),
  [applications/infra-core/README.md](../../applications/infra-core/README.md) (how to deploy)

## Problem

The assignment values that each microservice has its own storage and is **deployed independently** (§4.1). Until now one
`terraform apply` deployed everything from one state: a mistake in the data lake stopped the deployment of Reservations, and
every change could reach the tables and the history of the others. Some resources are still shared by all of them: the
bus, the HTTP API, the alarms topic and the bucket of the jars.

## Alternatives

### A. One Terraform for the whole system (what we had)
- **Pros:** one command deploys everything; a component uses the bus of another file directly; nothing is repeated.
- **Cons:** no independent deployment; one state, so one lock and one mistake for everybody.

### B. One Terraform, applied in parts with `-target`
- **Pros:** no change in the code.
- **Cons:** HashiCorp documents `-target` for exceptional cases, not for daily use; the state is still shared; the
  boundary depends on typing the right names.

### C. One Terraform per component, in the same repository
- **Pros:** each one has its own state, its own lock and its own `apply`; the infrastructure of a service is next to its
  code; a service cannot touch the table of another one.
- **Cons:** a deployment order (what is shared goes first); about five small files repeated in each component; to deploy
  everything there are several commands.

### D. One repository per microservice
- **Pros:** the strongest separation, also for permissions and pipelines.
- **Cons:** 15 repositories for three people; the contracts, the registry and the shared code would need versions and
  publishing.

## Decision

We choose **C**. Each component has a folder `infra/` with its Terraform and its own state, next to `architecture/`, where its code is. `infra-core/` keeps what is
shared and is deployed first: it publishes its names in one SSM parameter, and the components read that parameter, never the
state of another one. `functions.json` stays the only list of Lambdas: each `infra/` deploys the ones of its folder.

## Consequences

- **Good:** changing a service plans and locks only that service, and `destroy` on it leaves the rest alone.
- **Good:** what is repeated is only configuration. The logic is in three modules: `registry_functions`, `service_table` and
  `shared_context`.
- **Bad:** `infra-core` is still a common point. Changing the name of the bus means applying every component again.
- **Bad:** the first deployment and the clean-up have an order, written in the README of `infra-core`.
- **Bad:** the table of a service is in the same state as its Lambdas. Deploying new code does not touch the table, but
  `destroy` on a service deletes it with its data. That is what we want in `dev` (§17), not in production.
- **Bad:** whoever had the old version deployed must destroy it with the old code before updating, because the tables and
  the lake change state.
- **Risks and how they are watched:** two components with the same state `key` would overwrite each other: each one is
  named after its folder, and `backend.hcl` must not contain a `key`. A service without `infra/` is not deployed and nothing
  warns about it (noted in [terraform-cleanup.md](../terraform-cleanup.md)). It has only been checked with mocks: it needs one
  deployment on the emulator and one on AWS.

## Where it shows in the code

- `applications/infra-core/stack/shared.tf`: the parameter with what is shared.
- `applications/infra-core/modules/shared_context/`: how a component reads it.
- `applications/infra-core/modules/registry_functions/`: the Lambdas of one folder, read from `functions.json`.
- `applications/backend/data-lake/infra/` and `applications/backend/services/<service>/infra/`: the components.
