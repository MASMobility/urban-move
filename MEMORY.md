# MEMORY.md — UrbanMove
Shared working memory for teammates and agents. Maximum 200 lines.

How to write here (so merges do not clash):
- Append ONE line at the END of the right section: `- YYYY-MM-DD (who): fact`. Do not rewrite, reorder or delete other people's lines.
- Git merges concurrent appends automatically (see `.gitattributes`). If the file passes 200 lines, one person prunes it in a separate commit `chore(memory): prune`.
- Decisions that compare alternatives are ADRs (`docs/adr/`, skill `write-adr`): link them, do not copy them.
- Permanent rules belong in `AGENTS.md`. Never store secrets or personal data.

## Current status
- 2026-10-24 (Marcial): `backend/functions.json` designs 66 functions in 16 services, all `planned` (no Java code yet). Folders `frontend/`, `backend/`, `db/`, `infrastructure/` exist; only `backend/README.md` has content.
- 2026-10-24 (Marcial): the agent harness is set up: skills in `.claude/skills/`, SDD agents for OpenCode (`opencode.jsonc`) and Claude Code (`.claude/agents/`), check with `python scripts/check_harness.py`.
- 2026-12-08 (Sergio): added skill `aws-emulator` (AWS Agent Toolkit, recommended by aws/aws-emulator) to .claude/skills/; it covers AWS Emulator, an alternative to LocalStack for ADR-0001. See its PROVENANCE.md.
- 2026-12-08 (Marcial): OpenCode removed (the whole team uses Claude Pro): `opencode.jsonc` and `.opencode/` deleted, each SDD agent prompt now lives in its `.claude/agents/*.md`; earlier OpenCode lines and `scripts/check_harness.py` are gone.
- 2026-12-08 (Sergio): TF-01 done (fmt + validate pass, no apply yet): `infrastructure/bootstrap` (per-person S3 state bucket, native lockfile) and `infrastructure/envs/dev` (provider, owner prefix, tags, LabRole lookup, SSM secrets). ADR-0002 means each person deploys on demand; per-person remote state fits it.
- 2026-12-08 (Sergio): `docs/terraform-base-environment.drawio` shows TF-01 (state bucket, SSM, LabRole) solid and TF-03..TF-07 dashed; update it as each TF card lands. The skill's `drawio_url.py --open` fails on Windows: open the printed URL by hand.
- 2026-12-08 (Sergio): TF-02 done on branch feature/reusable_modules_TF-02: `infrastructure/modules/` lambda_function (base), http_lambda, event_consumer, scheduled_lambda, dynamodb_table, mart_builder; 14 `terraform test` runs pass with a mock provider. Not applied (no jars yet). Authorizer, s3 and Kinesis triggers left to TF-04/07/09.
- 2026-12-09 (Sergio): TF-04 done (fmt, dev validate, 3 module tests pass, not applied): `modules/http_api` (single HTTP API, $default stage, throttling, access logs, CORS, JWT + device-key authorizers), wired as `module "api"` in envs/dev with `jwt = null` until TF-03 Cognito lands.
- 2026-12-09 (Sergio): branch fix/align-with-architecture aligns this repo with the architecture repository (source of truth): ADR-0004..0007 imported, contracts in docs/contracts/, functions.json regenerated (94 planned functions, 15 services + data-platform), only 3 tables, Cognito, x-api-key, AWS Emulator target.
- 2026-12-10 (Sergio): TF-05 done on branch feature/event_bus_TF-05 (fmt, validate, all module tests pass; no apply): module `event_bus` (bus + 7-day archive), DLQ alarm in `event_consumer`, `envs/dev` wires bus, `<prefix>-alarms` SNS topic and one consumer per implemented sqs function of the registry (none yet: all planned).
- 2026-12-10 (Sergio): TF-06 done on branch feature/event_bus_TF-05: three service tables + module `outbox_pipe` (stream -> Pipe -> bus, DLQ + alarm); applied and tested end to end on AWS Emulator (outbox event reaches the bus, conditional writes and lock transaction reject the loser, GSIs work).


## Decisions (and why)
- 2026-12-08 (Marcial): OpenCode removed (the whole team uses Claude Pro): `opencode.jsonc` and `.opencode/` deleted, each SDD agent prompt now lives in its `.claude/agents/*.md`; earlier OpenCode lines and `scripts/check_harness.py` are gone.
- 2026-10-24 (Marcial): architecture is stateless serverless microservices (see AGENTS.md). Every Lambda is registered in `backend/functions.json`; the registry may run ahead of the code with `status: planned`.
- 2026-10-24 (Marcial): everything in the repository is written in English (code, READMEs, ADRs, specs, registry, skills, agents) to save tokens and keep one language; chat with the team can be Spanish.
- 2026-10-24 (Marcial): ADR-0001 same Terraform on LocalStack (local) and AWS (Academy/real); ADR-0002 Terraform state local per person; ADR-0003 one Lambda per handler (a handler is the Java entry point, not an endpoint). See docs/adr/.
- 2026-12-09 (Sergio): device API key for POST /telemetry/readings is a Lambda REQUEST authorizer (`x-device-key`), because HTTP APIs have no API keys/usage plans; the alternative, a separate REST API only for telemetry, adds a second API to run.
- 2026-12-09 (Sergio): the design lives in the architecture repository; when its api.json/events.json change, copy them to docs/contracts/ and regenerate functions.json in the same change. Roles are Cognito groups users/staff/admin; ADR-0008 replaces LocalStack with AWS Emulator and supersedes the LocalStack lines above.
- 2026-12-10 (Sergio): outbox = attribute `outbox {detailType, detail as JSON string}` written in the same conditional write; the Pipe forwards it with no code. So event-producing changes are never deletes (reservation release sets status released + ttl). Chosen over an enrichment Lambda per table: no extra code or registry entries. Recorded as ADR-0009; format in db/README.md; propose it to the architecture repository.
- 2026-12-12 (Alejandra): `docs/assignment.md` (official assignment) wins over everything else; the architecture repository is temporary, so ADRs and contracts are changed here.
- 2026-12-13 (Alejandra): `zone-catalog` is a fast mart in DynamoDB, no longer `curated/zones` in the lake (assignment section 8); Zones stays stateless. Its table lands with the other marts in TF-10.
- 2026-12-13 (Alejandra): Terraform has three levels: `modules/` (bricks), `stack/` (what UrbanMove is: the wiring, no provider) and `envs/<env>/` (provider, state backend, per-person inputs and that environment's values). A new environment is a sibling of `envs/dev` that calls `stack` with its own values, so the wiring is never copied. Shared state for a future prod changes ADR-0001 (state is per person).
- 2026-12-13 (Alejandra): ADRs are living documents: when a decision changes, its ADR is edited (git keeps the history), not amended by a new one. Old 0001, 0002 and 0008 were merged into 0001, old 0004 and 0005 into 0003, and the rest renumbered: 0003→0002, 0006→0004, 0007→0005, 0009→0006. Lines above this one use the old numbers.
- 2026-12-13 (Alejandra): load tests use Locust instead of Gatling, because assignment §15 values "Pruebas de carga con Locust sobre reservas o viajes" by name. Where they live is still to be decided; Locust goes into requirements.txt when the first test is written.
- 2026-12-13 (Alejandra): outbox events are now one item each, written in the same transaction as the change (ADR-0006), because some changes publish two events; a reservation is released with a delete again.
- 2026-12-13 (Alejandra): contracts now cover assignment §5 and §3.1: vehicle states `low_battery` and `ready_for_service`, maintenance order status `ready`, and `endZoneId` when finishing a ride. Every transition is in `docs/vehicle-states.md`.
- 2026-12-13 (Alejandra): function names have at most 32 characters (the registry check enforces it): with the `urbanmove-<owner>-<env>-` prefix, longer ones pass AWS's limit of 64. 25 planned functions were renamed.
- 2026-12-13 (Alejandra): SnapStart works now: every Lambda is published behind the alias `live` and every trigger calls the alias. On for `target = "aws"`, off on the emulator.
- 2026-12-21 (Sergio): project layout is now `documents/` (was `docs/`; SDD specs go to `documents/specs/`), `devops/infrastructure/` (was `infrastructure/`) and `services/{backend,frontend,db}/`, to separate documentation, automation and our own code; older lines here keep the old paths.
- 2026-12-21 (Sergio): `devops/` is split into `documentation/`, `testing/`, `deployment/` and `monitoring/`, one folder of automation scripts per area; Terraform moved to `devops/deployment/infrastructure/`.
- 2026-12-22 (Sergio): one folder per microservice under `services/`, hexagonal (ADR-0007): registry is `services/functions.json` with the tables in `services/README.md`; handlers live in `<service package>.adapters.in` (the check enforces it); `services/backend/` and `services/db/` are gone, each table is documented in its owner's README and the lake and marts in `services/data-platform/README.md`; `services/shared/` only when a second service needs it. Older lines keep the old paths.
- 2026-12-24 (Sergio): team decision: `services/` is now `applications/`; each service has `architecture/` (its Maven module) and `infrastructure/` (its Terraform), general Terraform is `applications/platform/`, the frontend splits into `clients/`, `maintenance/` and `dashboard/`, and `devops/` keeps only workflow scripts (`documentation/` moved into `deployment/`, used on deploy).
- 2026-12-24 (Sergio): per-service Terraform (ADR-0008): `applications/<service>/infrastructure/` declares its table and calls `platform/modules/microservice`; `stack/services.tf` composes them (one state); services without a folder use the generic module until theirs is created.

## Pitfalls and lessons
- 2026-10-24 (Marcial): OpenCode silently skips markdown agents with invalid frontmatter; define agents in `opencode.jsonc`, not in `.opencode/agents/`.
- 2026-10-24 (Marcial): `SKILL.md` frontmatter must be strict YAML: quote any `description` that contains `: `. Names must equal the folder name and descriptions stay under 1024 characters.
- 2026-10-24 (Marcial): `node --test` exits 0 when there are no JS tests, so it proves nothing for the Java backend.
- 2026-10-24 (Marcial): AWS Academy cannot create IAM roles (use `LabRole`) and HTTP API integrations time out after 30 s.
- 2026-10-24 (Marcial): LocalStack has no free tier without account since 2026-03: needs a per-person token, and API Gateway v2 (HTTP API) is not in the Hobby plan (is in Student). Verify before writing Terraform.
- 2026-12-08 (Sergio): AWS Emulator in Docker on Windows exits with `server I/O error: Operation not permitted` when `~/.aws/emulator/<port>` is bind-mounted from the host. Workaround: `--tmpfs /home/emulator/.aws:uid=1000`, then copy `config`, `emulator_credentials`, `ca.pem` out with `docker exec cat` (not `docker cp`, it cannot see tmpfs). From Git Bash pass Windows paths (`cygpath -w`) in AWS_CA_BUNDLE etc. to terraform, and `MSYS_NO_PATHCONV=1` for SSM paths.
- 2026-12-09 (Sergio): validating envs/dev after a real `init` fails on credentials (S3 backend in .terraform); use a throwaway `TF_DATA_DIR` for `init -backend=false` + `validate`.
- 2026-12-09 (Sergio): AWS Emulator 1.0.1168 runs both API Gateway flavours end to end (HTTP API: JWT with an emulator Cognito pool, Lambda REQUEST authorizer, throttling; REST: Cognito authorizer, API keys + usage plan, throttling). Invoke URL: https://127.0.0.1:9297/_aws/execute-api/<apiId>[/<stage>]/<path>. Without `lambda:AddPermission` the route answers 500, as in AWS. A JWT authorizer with a non-existent issuer fails at creation (it fetches the OIDC config). Windows curl (schannel) rejects the emulator cert for 127.0.0.1: use Python/SDK with ca.pem.
- 2026-12-09 (Sergio): `node --test <dir>` fails on Node 24 (it takes the directory as a file); run `node --test .claude/skills/functions-registry/scripts/functions.test.mjs` or fix the command in AGENTS.md and CI.
- 2026-12-10 (Sergio): `terraform validate` of envs/dev after a real `init` tries the S3 backend and needs credentials; validate with a throwaway `TF_DATA_DIR` plus `init -backend=false`.
- 2026-12-10 (Sergio): on AWS Emulator, EventBridge -> SQS delivery honours the queue policy (as AWS does): a queue without a policy for events.amazonaws.com silently gets nothing (see `docker logs aws-emulator`). `TF_VAR_lab_role_name=null` is the string "null": use a tfvars file with `lab_role_name = null`.

## Next steps
- 2026-10-24 (Marcial): share the infrastructure sketch to compare it with `functions.json`.
- 2026-10-24 (Marcial): `db/`, `frontend/` and `infrastructure/` READMEs have a first version; complete them as code appears. ADR-0001..0003 exist; the bus ADR is pending research.
- 2026-10-24 (Marcial): research AWS infrastructure and the event bus (EventBridge/SNS/SQS) before deciding; the ADR on the bus is pending that research.
- 2026-12-09 (Sergio): after TF-03, set `jwt` in envs/dev from module.cognito; register the device-key authorizer Lambda in functions.json and set `device_authorizer`.
- 2026-12-09 (Sergio): docs/terraform-base-environment.drawio has no Kinesis/Firehose, Scheduler or Pipes yet; add them (and label "Service tables" as the 3 tables of ADR-0004) as their TF cards land.
- 2026-12-10 (Sergio): TF-10 wires the `data-platform-build-*` consumers with `mart_builder`; IAM from `uses` for consumers lands with TF-06/07/10.
- 2026-12-13 (Alejandra): known fixes left on purpose for later, with their reasons, are in `docs/terraform-cleanup.md` ("Fixes that do change behaviour"); the two that block the first Java service are wiring the HTTP routes in `stack` and accepting or changing ADR-0002.
- 2026-12-22 (Sergio): with the first Java handler create `services/pom.xml` (parent), `services/mvnw` and the CI job `./mvnw test`; the jar rules (one shaded jar per service at `target/<service>.jar`, which Terraform expects) are in "Packaging" of `services/README.md`.

## Deferred (not done on purpose: implement when we know more about AWS and Terraform)
The agent harness (skills, SDD agents, registry check, memory, CI file) is enough for now. Everything below waits.
- 2026-10-24 (Marcial): research how to organize the AWS infrastructure and the event bus (EventBridge, SNS, SQS) and write its ADR. The research card has the questions to answer first.
- 2026-10-24 (Marcial): verify the LocalStack plan and token for the team, and that API Gateway v2, EventBridge, SQS and Lambda with Java work as the design expects (ADR-0001 risk).
- 2026-10-24 (Marcial): write the Terraform: modules, variables, per-person prefix in resource names, `init`/`plan`/`apply` commands, observability, scaling, and the "Recoger la mesa" table of `infrastructure/README.md`.
- 2026-10-24 (Marcial): fill the Verification table of `AGENTS.md` and the CI jobs as each layer appears (Java `./mvnw test`, Terraform `fmt`/`validate`, frontend scripts); update the reviewer allowlist in `opencode.jsonc`.
- 2026-10-24 (Marcial): review the infrastructure sketch against `backend/functions.json` and the PDF requirements.
- 2026-10-24 (Marcial): `db/` keys, access patterns and seeds; create the Astro project (one app or three) and its mobile performance budget.
- 2026-10-24 (Marcial): create one Trello card per function from `functions.json` (approach undecided: API script, MCP or CSV).
- 2026-10-24 (Marcial): undecided and low priority: Gatling location; splitting `functions.json` per service if merges conflict; translating our own skills (`functions-registry`, `project-readmes`, `write-adr`) to English; a markdownlint config.
- 2026-10-24 (Marcial): never exercised yet: the OpenCode Tab switch to `coordinator`, the GitHub CI run, and a full SDD spec through implementation. In Claude Code the reviewer's read-only Bash is only a prompt rule (OpenCode enforces it).
