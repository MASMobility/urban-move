# AGENTS.md — UrbanMove

UrbanMove is a Cloud Computing final project (ULPGC): a distributed urban mobility system (bicycles and scooters) **100% serverless on AWS**.

## Top priority: the assignment
[`documents/assignment.md`](documents/assignment.md) is the official assignment (in Spanish, word for word). **It wins over everything else**: this file, ADRs, contracts, specs, skills, existing code and your own suggestions.
- Before you propose, plan, change or review anything, read the sections that affect it and respect every requirement.
- If something contradicts it, change that something, never the assignment. If the fix is outside your task, tell the user which section it breaks.
- If a request from the user contradicts it, say so and name the section before you act.
- Never edit the requirements in `documents/assignment.md`.

Order when documents disagree: assignment, then accepted ADRs, then contracts, then code.

## Layout
A monorepo: everything that builds the system is in `applications/`, with one folder per layer. Every folder has its own `README.md` and the root has one too.

| Folder | Content |
|---|---|
| `applications/frontend/` | Astro + Tailwind CSS client apps, one folder each: `clients/` (users), `maintenance/` (maintenance and operations) and `dashboard/`. |
| `applications/backend/` | Java Lambdas, grouped by purpose: `services/<service>/` (one per microservice), `data-lake/` and `data-marts/` (independent Lambdas). Each of them has `architecture/` (the Java code: one Maven module per service, or one per independent Lambda), `infra/` (its Terraform) and `integration-tests/`. `shared/` is code for any of them (what only the lake uses goes in `data-lake/architecture/shared/`) and `quality-checks/` checks the structure and the coverage of the whole backend. Built with the Maven Wrapper (`./mvnw`). `applications/backend/functions.json` registers every function. |
| `applications/infra-core/` | Terraform of what everybody shares (bus, API, alarms, bucket of the jars) and the reusable modules. Lambdas are never listed by hand: the module `registry_functions` reads them from `applications/backend/functions.json`. |
| `devops/` | Automation scripts for workflows: `testing/`, `deployment/` (with `deployment/documentation/`, run on deploy) and `monitoring/` (see `devops/README.md`). |
| `documents/` | The assignment (`documents/assignment.md`), the diagrams (`documents/architecture/`, Structurizr), ADRs (`documents/adr/`), the data model (`documents/data-model.md`: who owns each table and the data lake zones), the vehicle states (`documents/vehicle-states.md`: which event and service control each change), and the contracts (`documents/contracts/`: `api.json`, `events.json`, `events.schema.json`). |

Stack: Terraform, Java, Astro, Locust (Python load tests, named in assignment §15; location to be decided). Only serverless AWS services: Lambda, API Gateway (one HTTP API), Cognito, DynamoDB, SQS/SNS/EventBridge (with Pipes and Scheduler), S3, Athena/Glue, CloudWatch, and for the marts Aurora Serverless and Neptune Serverless (justified in `applications/backend/data-marts/README.md`). No EC2/ECS/RDS unless explicitly justified.

## Shared agent structure
- `AGENTS.md` is the single source of truth for agent instructions (`CLAUDE.md` imports it, so Claude Code always loads it).
- `.claude/skills/` holds the versioned skills; Claude Code reads it. No symlinks (Windows compatibility). Third-party skills include a `LICENSE` and a `PROVENANCE.md` (origin and local changes). Review a skill's `SKILL.md` and scripts before installing it.
- SDD agents (coordinator, planner, implementer, reviewer) are defined in `.claude/agents/` (prompt and permissions in one file). Run the coordinator with `claude --agent coordinator`, or set `"agent": "coordinator"` in your git-ignored `.claude/settings.local.json`.
- SDD (spec, plan, tasks in `documents/specs/NNN-name/`): skill `sdd`. `tasks.md` is the shared task list: anyone can take a task by setting its Owner.
- Personal Claude Code config (MCP servers, keys, default agent) goes in the git-ignored `.claude/settings.local.json` or `~/.claude/`. Never put secrets in `.claude/settings.json`.

## Architecture: stateless by default
The design is in `documents/adr/` and `documents/contracts/`. It came from the architecture repository, which is temporary: change the design here, and do not copy its contracts over these. If code and those documents disagree, the documents win (and the assignment wins over both).
- **Serverless microservices**: 15 services, each a set of Lambdas (`applications/backend/services/<service>/`) with a single responsibility and independent deployment: its Terraform is in its `infra/`, with its own state (ADR-0008). It reads what is shared through `modules/shared_context`, never the state of another component.
- **Independent Lambdas** (`applications/backend/data-lake/architecture/<name>/` and `applications/backend/data-marts/architecture/<name>/`): they belong to no microservice; an event, a new file or a schedule starts them. They are the steps of the data lake (`ingest-events`, `validate-events`, `curate-events` and, for the readings of the vehicles, `curate-telemetry`) and the mart builders (`build-*`). Each one has its own jar; `applications/backend/shared/` and `applications/backend/data-lake/architecture/shared/` are libraries, not Lambdas.
- **Stateless by default** (ADR-0003): compute keeps nothing between invocations, and a service owns a table only when it must refuse a competing action at the instant it happens. Data is either **state** (one DynamoDB table per service, for what cannot wait or has a race) or a **mart** (`applications/backend/data-marts/README.md`: what each one holds, how to query it and why). Today `reservations`, `maintenance-orders` and `relocation-orders` have their table; `availability` and `rides` will get theirs with their service. A new table changes ADR-0003, with its reason.
- **Races** (ADR-0003): each race is guarded by its owner with a conditional write (409/412 for the loser); conflicts between services are fixed by compensation in Reservations. Reservation expiry uses one EventBridge Scheduler schedule per reservation.
- **Marts inform, owners decide**: marts are built from the lake, one Lambda each, and are as recent as it (about 7 minutes behind, 20 in quiet hours). Users (planned) and Fleet are in Aurora, Bookings, Demand and Zones in DynamoDB, Rides in Neptune, Maintenance and Relocation in Parquet read with Athena. Services read the marts, never the lake. A mart may inform a decision only if a wrong answer is caught and compensated. Only mart builders write marts.
- **Authentication** (ADR-0004): Amazon Cognito (mandatory TOTP MFA). API Gateway's JWT authorizer validates every token; roles are the Cognito groups `users`, `staff`, `admin`. Personal data stays in Cognito: **events carry the `userId` only**.
- **Edge** (ADR-0005): one HTTP API. `POST /telemetry/readings` goes to the SQS queue in front of the Telemetry service, which publishes each reading as an event (ADR-0010), guarded by a device key (`x-api-key`) checked by a Lambda authorizer.
- **Events**: EventBridge bus with one SQS queue and DLQ per consumer. Stateful services write each event as its own item in the same transaction as the change, and their table's stream publishes it through EventBridge Pipes (outbox, ADR-0006); stateless ones call PutEvents.
- **Idempotent handlers**: events are delivered at least once. Consumers deduplicate on `eventId`; ids are deterministic where a retry must produce the same event (UUIDv5: `rideId` from `reservationId`, `vehicleId` from the serial number).
- **Data lake**: S3 `raw/` -> `trusted/` -> `curated/`, the complete history; every mart can be rebuilt from it.

## Single source of truth: `applications/backend/functions.json`
Every Lambda is registered in `applications/backend/functions.json`. Packaging, Terraform, and the README tables come from this file.
- When you add, rename, delete, or change a function's trigger, permissions, or events, **update `functions.json` in the same change**.
- Run `node .claude/skills/functions-registry/scripts/functions.mjs sync` (skill `functions-registry`) and make sure `... check` passes.

## Verification
Run from the repo root. Run the checks of every layer you touched before calling a task done. A layer's command may not exist yet: say so, do not invent it.

| Layer | Check |
|---|---|
| Function registry | `node .claude/skills/functions-registry/scripts/functions.mjs check` |
| Registry tool | `node --test ".claude/skills/functions-registry/scripts/*.test.mjs"` |
| Backend (Java) | `./mvnw test` inside `applications/backend/` (`mvnw.cmd` on Windows) |
| Infrastructure | `terraform fmt -check -recursive applications`; after `init -backend=false`, `terraform -chdir=<folder> validate` for `infra-core/bootstrap`, `infra-core/envs/dev`, `backend/data-lake/infra`, `backend/data-marts/infra` and each `backend/services/<service>/infra`, and `terraform -chdir=<folder> test` for each module, `infra-core/stack`, `backend/data-lake/infra` and `backend/data-marts/infra` (build the jars first: `./mvnw package` inside `applications/backend/`) |
| Frontend | `npm --prefix applications/frontend run build` (add the test script names here when `applications/frontend/package.json` exists) |

`node --test` only covers the registry tool; backend tests are Java.

## Conventions
- **Language: English everywhere in the repository** (code, comments, READMEs, ADRs, specs, `functions.json`, skills, agents, `MEMORY.md`), except `documents/assignment.md`: it saves tokens and keeps one language. Talking to the team in chat can be in Spanish; what gets written to a file is English. The course PDF is written separately.
- Domain events use the EventBridge envelope with `detail.metadata` (`eventId`, `eventType`, `schemaVersion`, `occurredAt`, `producer`, `correlationId`, `causationId`) and `detail.data`, validated against `documents/contracts/events.schema.json` (`additionalProperties: false`).
- Diagrams: text in `documents/architecture/workspace.dsl` (Structurizr, C4 model): one model and several views. A change in the architecture changes it too. How to see and check it: `documents/architecture/README.md`.
- READMEs per folder: skill `project-readmes`. Architecture decisions that compare alternatives: skill `write-adr`, in `documents/adr/`. Each fact lives in a single README; the others link to it.
- **Hexagonal structure** (`applications/backend/README.md`): inside each Java module the packages are `domain/model`, `domain/rules`, `ports/in`, `ports/out`, `application`, `adapters/in` (the handlers), `adapters/out` (AWS) and `configuration`. `domain`, `ports` and `application` use only Java, never AWS or JSON libraries; `HexagonalStructureTest` checks it.
- Code style and naming follow the existing code and the folder READMEs. Java and Terraform carry no comments: a name says what, and the README or the ADR says why.

### Code style
Write new code like `applications/backend/data-lake/`. The full rules are in `applications/backend/README.md`, "How the code is written".
- **Small functions:** Java methods have 1 to 4 lines and do one thing. Longer ones are only `try`/`catch` or one call to AWS split over several lines.
- **Reading order:** the public method first, then the private ones in the order it calls them.
- **Isolated dependencies:** only `adapters/out` calls AWS, behind an interface of `ports/out`, and only `configuration` chooses the implementation. An interface exists only where something can change.
- **Immutable data:** records, and streams instead of loops.
- **Tests:** the name is a sentence that says the behaviour (`aRetryOfTheSameBatchWritesTheSameFile`), and in-memory doubles replace AWS.
- **Terraform:** one responsibility per module, a `description` in every variable and output, and its own `terraform test`.

## Known pitfalls
- **Target environment** (ADR-0001): the same Terraform runs on AWS Emulator (local development, `target = "emulator"`) and on AWS (Academy or real). AWS Academy cannot create IAM roles: use `LabRole`. LocalStack Hobby has no HTTP API, so it is not used. The emulator creates Java Lambdas but does not run them: Java is tested with unit tests and, for the data lake and the marts, with `LakePipelineIT`, `TelemetryPipelineIT` and `MartBuildersIT` (`applications/backend/README.md`).
- **Terraform state** (ADR-0001) lives in each person's own S3 bucket (`applications/infra-core/bootstrap`), one file per component; never commit it. `infra-core` is deployed first and destroyed last; `data-marts` goes after `data-lake`.
- **Lambdas** (ADR-0002): one per handler. Names have at most 32 characters (AWS allows 64 with the prefix). Triggers call the alias `live`, never the bare function, or SnapStart has no effect. A handler is the Java class/method Lambda runs; not every handler is an HTTP endpoint.
- **API Gateway** HTTP APIs time out after 30 s; long jobs must be asynchronous.

## Workflow
- Read `MEMORY.md` first.
- Small or local changes: do them directly. New services, new flows, or changes across services, `functions.json` or Terraform: plan first. For features that deserve a spec, use the SDD coordinator agent.
- Keep each change focused on one function, service, or concern.
- When you finish, say what changed, which checks you ran and their result, and what is left.

## Memory
- At the start, read `MEMORY.md` to learn the project status and decisions made.
- When you finish a task, append one line (`- YYYY-MM-DD (who): fact`) at the end of the right section: status, decision (with its why), pitfall, or next step. Never rewrite or reorder other people's lines; `.gitattributes` makes concurrent appends merge cleanly.
- Maximum 200 lines. Over that, one person prunes it in a separate commit (`chore(memory): prune`).
- Architecture decisions that compare alternatives are ADRs (`write-adr`): link the ADR instead of copying it.
- If something becomes a permanent rule, propose moving it to `AGENTS.md`.
- Never store sensitive data (keys, tokens, personal data).

## Boundaries
- ✅ Always: keep `functions.json` in sync with the handlers, run the checks of what you touched, update `MEMORY.md` after finishing a task.
- ⚠️ Ask first: new dependencies, new folders outside the layout, changes to event or data formats, and anything that creates AWS resources or costs (`terraform apply`, `aws` commands).
- 🚫 Never: commit credentials, tokens, or account IDs (`terraform.tfvars` and `*.tfstate` stay in `.gitignore`); edit by hand the generated blocks of `applications/backend/README.md`; read or write another service's tables; change a third-party skill without recording it in its `PROVENANCE.md`.
