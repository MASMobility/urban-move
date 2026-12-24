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
A monorepo with three top-level folders: `documents/` (design and documentation), `devops/` (automation scripts used by workflows) and `applications/` (the code of our own services, one folder per microservice, ADR-0007). Every folder has its own `README.md` and the root has one too. `.claude/` and `.github/` stay at the root because their tools require it.

| Folder | Content |
|---|---|
| `applications/frontend/` | Astro + Tailwind CSS client apps, one folder each: `clients/` (users), `maintenance/` (maintenance and operations) and `dashboard/`. |
| `applications/` | `functions.json` registers every function; `README.md` holds the shared rules (layout, table ownership, outbox format) and the generated tables. Built with the Maven Wrapper (`./mvnw`). |
| `applications/<service>/` | One folder per microservice: `infrastructure/` is its Terraform module, composed by `applications/platform/stack/services.tf` (ADR-0008), and `architecture/` is its Java Maven module, hexagonal (ADR-0007): `domain/`, `application/`, `adapters/in/` (Lambda handlers), `adapters/out/` (DynamoDB, EventBridge, marts). Its README documents its API and, if it owns one, its table (keys, access patterns, conditional writes). |
| `applications/data-platform/` | Ingest, data lake zones (`raw/`, `trusted/`, `curated/`), mart builders and seeds. |
| `applications/shared/` | Technical code shared by several services (event envelope, deduplication, logs); created when a second service needs it, never domain logic or table access. |
| `applications/platform/` | General Terraform (bootstrap, environments, modules, stack). It reads `applications/functions.json` to create Lambdas, routes and IAM; it does not list them by hand. |
| `devops/` | Automation scripts for workflows in `testing/`, `deployment/` (with `deployment/documentation/`, run on deploy) and `monitoring/` (see `devops/README.md`). |
| `documents/` | The assignment (`documents/assignment.md`), `.drawio` diagrams, ADRs (`documents/adr/`), the vehicle states (`documents/vehicle-states.md`: which event and service control each change), and the contracts (`documents/contracts/`: `api.json`, `events.json`, `events.schema.json`). |

Stack: Terraform, Java, Astro, Locust (Python load tests, named in assignment §15; location to be decided). Only serverless AWS services: Lambda, API Gateway (one HTTP API), Cognito, DynamoDB, SQS/SNS/EventBridge (with Pipes and Scheduler), Kinesis/Firehose, S3, Athena/Glue, CloudWatch. No EC2/ECS/RDS unless explicitly justified.

## Shared agent structure
- `AGENTS.md` is the single source of truth for agent instructions (`CLAUDE.md` imports it, so Claude Code always loads it).
- `.claude/skills/` holds the versioned skills; Claude Code reads it. No symlinks (Windows compatibility). Third-party skills include a `LICENSE` and a `PROVENANCE.md` (origin and local changes). Review a skill's `SKILL.md` and scripts before installing it.
- SDD agents (coordinator, planner, implementer, reviewer) are defined in `.claude/agents/` (prompt and permissions in one file). Run the coordinator with `claude --agent coordinator`, or set `"agent": "coordinator"` in your git-ignored `.claude/settings.local.json`.
- SDD (spec, plan, tasks in `documents/specs/NNN-name/`): skill `sdd`. `tasks.md` is the shared task list: anyone can take a task by setting its Owner.
- Personal Claude Code config (MCP servers, keys, default agent) goes in the git-ignored `.claude/settings.local.json` or `~/.claude/`. Never put secrets in `.claude/settings.json`.

## Architecture: stateless by default
The design is in `documents/adr/` and `documents/contracts/`. It came from the architecture repository, which is temporary: change the design here, and do not copy its contracts over these. If code and those documents disagree, the documents win (and the assignment wins over both).
- **Serverless microservices**: 15 services, each a set of Lambdas (`applications/<service>/`) with a single responsibility and independent deployment, plus the data platform (`applications/data-platform/`: ingest, lake, mart builders).
- **Stateless by default** (ADR-0003): compute keeps nothing between invocations, and a service owns a table only when it must refuse a competing action at the instant it happens. Today only `reservations`, `maintenance-orders` and `relocation-orders` have one (DynamoDB, conditional writes). A new table changes ADR-0003, with its reason.
- **Races** (ADR-0003): each race is guarded by its owner with a conditional write (409/412 for the loser); conflicts between services are fixed by compensation in Reservations. Reservation expiry uses one EventBridge Scheduler schedule per reservation.
- **Marts inform, owners decide**: fast marts (Fleet, Rides, Booking, Alerts, zone catalog; DynamoDB, 1-2 s behind) and analytical marts (Users, Maintenance, Operations, Demand; Athena over `curated/`, minutes behind) are read-only for services. A mart may inform a decision only if a wrong answer is caught and compensated. Only mart builders write marts.
- **Authentication** (ADR-0004): Amazon Cognito (mandatory TOTP MFA). API Gateway's JWT authorizer validates every token; roles are the Cognito groups `users`, `staff`, `admin`. Personal data stays in Cognito: **events carry the `userId` only**.
- **Edge** (ADR-0005): one HTTP API. `POST /telemetry/readings` goes straight to Kinesis, guarded by a device key (`x-api-key`) checked by a Lambda authorizer.
- **Events**: EventBridge bus with one SQS queue and DLQ per consumer. Stateful services write each event as its own item in the same transaction as the change, and their table's stream publishes it through EventBridge Pipes (outbox, ADR-0006); stateless ones call PutEvents.
- **Idempotent handlers**: events are delivered at least once. Consumers deduplicate on `eventId`; ids are deterministic where a retry must produce the same event (UUIDv5: `rideId` from `reservationId`, `vehicleId` from the serial number).
- **Data lake**: S3 `raw/` -> `trusted/` -> `curated/`, the complete history; every mart can be rebuilt from it.

## Single source of truth: `applications/functions.json`
Every Lambda is registered in `applications/functions.json`. Packaging, Terraform, and the README tables come from this file.
- When you add, rename, delete, or change a function's trigger, permissions, or events, **update `functions.json` in the same change**.
- Run `node .claude/skills/functions-registry/scripts/functions.mjs sync` (skill `functions-registry`) and make sure `... check` passes.

## Verification
Run from the repo root. Run the checks of every layer you touched before calling a task done. A layer's command may not exist yet: say so, do not invent it.

| Layer | Check |
|---|---|
| Function registry | `node .claude/skills/functions-registry/scripts/functions.mjs check` |
| Registry tool | `node --test ".claude/skills/functions-registry/scripts/*.test.mjs"` |
| Backend (Java) | `./mvnw test` inside `applications/` (`mvnw.cmd` on Windows) |
| Infrastructure | `terraform -chdir=applications/platform fmt -check -recursive`; `terraform -chdir=<stack> validate` for `bootstrap` and `envs/dev` (after `init -backend=false`); `terraform -chdir=applications/platform/modules/<module> test` for each module |
| Frontend | `npm --prefix applications/frontend run build` (add the test script names here when `applications/frontend/package.json` exists) |

`node --test` only covers the registry tool; backend tests are Java.

## Conventions
- **Language: English everywhere in the repository** (code, comments, READMEs, ADRs, specs, `functions.json`, skills, agents, `MEMORY.md`), except `documents/assignment.md`: it saves tokens and keeps one language. Talking to the team in chat can be in Spanish; what gets written to a file is English. The course PDF is written separately.
- Domain events use the EventBridge envelope with `detail.metadata` (`eventId`, `eventType`, `schemaVersion`, `occurredAt`, `producer`, `correlationId`, `causationId`) and `detail.data`, validated against `documents/contracts/events.schema.json` (`additionalProperties: false`).
- Diagrams: skill `aws-architecture-diagram`, output to `documents/*.drawio`.
- READMEs per folder: skill `project-readmes`. Architecture decisions that compare alternatives: skill `write-adr`, in `documents/adr/`. Each fact lives in a single README; the others link to it.
- Code style, naming and comment language follow the existing code and the folder READMEs.

## Known pitfalls
- **Target environment** (ADR-0001): the same Terraform runs on AWS Emulator (local development, `target = "emulator"`) and on AWS (Academy or real). AWS Academy cannot create IAM roles: use `LabRole`. LocalStack Hobby has no HTTP API, so it is not used.
- **Terraform state** (ADR-0001) lives in each person's own S3 bucket (`applications/platform/bootstrap`); never commit it.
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
- 🚫 Never: commit credentials, tokens, or account IDs (`terraform.tfvars` and `*.tfstate` stay in `.gitignore`); edit by hand the generated blocks of `applications/README.md`; read or write another service's tables; change a third-party skill without recording it in its `PROVENANCE.md`.
