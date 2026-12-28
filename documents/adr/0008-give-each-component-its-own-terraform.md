# ADR-0008: Each microservice and the data lake have their own Terraform and their own state

- **Status:** Proposed (already in the code of the data lake branch, waiting for the team to agree). The team accepted
  option D on 2026-12-24
- **Date:** 2026-12-24 (last changed 2026-12-28)
- **Decided by:** Alejandra Rodríguez (proposal). Option D was proposed by Ángel Sergio Reyes Guedes
- **Related:** [ADR-0001](0001-deploy-with-terraform-on-aws-emulator-and-aws.md) (one copy and one state bucket per
  person), [ADR-0003](0003-stateless-services-and-race-guards.md) (who owns a table),
  [ADR-0007](0007-one-folder-per-service-with-hexagonal-architecture.md) (one folder per service),
  [applications/infra-core/README.md](../../applications/infra-core/README.md) (how to deploy)

## Problem

The assignment asks for each microservice to have its own storage and to be **deployed independently** (§4.1). With one
`terraform apply` and one state for everything, a mistake in the data lake stops the deployment of Reservations, and every
change can reach the tables and the history of the others. Some resources are still shared by all of them: the bus, the HTTP
API, the alarms topic and the bucket of the jars. We also deploy on AWS Academy, one copy per person, so deploying everything
must not become a long manual job.

## Alternatives

### A. One Terraform for the whole system (the first layout)
- **Pros:** one command deploys everything; a component uses the bus of another file directly; nothing is repeated.
- **Cons:** no independent deployment: one state, so one lock and one mistake for everybody. A table is far from the code
  of its service, and every branch edits the same files.

### B. One Terraform, applied in parts with `-target`
- **Pros:** no change in the code.
- **Cons:** HashiCorp documents `-target` for exceptional cases, not for daily use; the state is still shared; the
  boundary depends on typing the right names.

### C. One Terraform and one state per component, in the same repository
- **Pros:** each one has its own state, its own lock and its own `apply`; the infrastructure of a service is next to its
  code; a mistake in one component does not stop the others.
- **Cons:** a deployment order (what is shared goes first); about five small files repeated in each component; one `apply`
  per component, up to 16 when every service has its own.

### D. One module per service, composed by one stack (chosen before)
- **Pros:** the infrastructure of a service is also next to its code; one `apply` deploys everything, with no order to
  remember; a service without its own folder is deployed too, by the generic module.
- **Cons:** still one state, so the services are not deployed independently.

### E. One repository per microservice
- **Pros:** the strongest separation, also for permissions and pipelines.
- **Cons:** 15 repositories for three people; the contracts, the registry and the shared code would need versions and
  publishing.

## Decision

We choose **C**. Each component has a folder `infra/` with its Terraform and its own state, next to `architecture/`, where its
code is. `infra-core/` keeps what is shared and is deployed first: it publishes its names in one SSM parameter, and the
components read that parameter, never the state of another one. `functions.json` stays the only list of Lambdas: each `infra/`
deploys the ones of its folder.

D was chosen because C looked like too much work for the deadline: 16 `apply` commands per person, and shared resources read
through remote state. The parameter avoids the remote state, and a loop runs every `apply` (README of `infra-core`).

**Deploying everything at once does not need a shared state.** The plan is a pipeline, not built yet, that applies `infra-core`
and then the components in parallel. What makes them independent is that each one has its own state, not who starts the
deployment: if one fails, the others finish.

The folders that ADR-0007 calls `applications/<service>/`, `applications/data-platform/` and `applications/platform/` are here
`applications/backend/services/<service>/`, `applications/backend/data-lake/` (with `data-marts/`) and
`applications/infra-core/`, and `infrastructure/` is `infra/`. The team must agree on these names too.

## Consequences

- **Good:** changing a service plans and locks only that service, and `destroy` on it leaves the rest alone.
- **Good:** what is repeated is only configuration. The logic is in three modules: `registry_functions`, `service_table` and
  `shared_context`.
- **Bad:** `infra-core` is still a common point. If it fails, nothing else should be deployed, and changing the name of the bus
  means applying every component again.
- **Bad:** the first deployment and the clean-up have an order, written in the README of `infra-core`.
- **Bad:** the table of a service is in the same state as its Lambdas. Deploying new code does not touch the table, but
  `destroy` on a service deletes it with its data. That is what we want in `dev` (§17), not in production.
- **Bad:** whoever had the old version deployed must destroy it with the old code before updating, because the tables and
  the lake change state.
- **Bad:** the credentials of AWS Academy expire with each session, so a pipeline on GitHub needs new ones every time. The loop
  on each person's computer does not.
- **Risks and how they are watched:** two components with the same state `key` would overwrite each other: each one is
  named after its folder, and `backend.hcl` must not contain a `key`. A service without `infra/` is not deployed and nothing
  warns about it (noted in [terraform-cleanup.md](../terraform-cleanup.md)); the pipeline can check it. All this has only been
  checked with mocks: it needs one deployment on the emulator and one on AWS.

## Where it shows in the code

- `applications/infra-core/stack/shared.tf`: the parameter with what is shared.
- `applications/infra-core/modules/shared_context/`: how a component reads it.
- `applications/infra-core/modules/registry_functions/`: the Lambdas of one folder, read from `functions.json`.
- `applications/backend/data-lake/infra/` and `applications/backend/services/<service>/infra/`: the components.
