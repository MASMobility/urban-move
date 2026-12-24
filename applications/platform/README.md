# infrastructure — deployment with Terraform

All the infrastructure is **serverless** and is defined with Terraform: one HTTP API (API Gateway v2) with a
Cognito JWT authorizer, Lambda for every service, an EventBridge bus with one SQS queue and DLQ per consumer,
three DynamoDB tables (Reservations, Maintenance orders, Relocation orders) whose streams publish through
EventBridge Pipes, EventBridge Scheduler for reservation expiry, Kinesis and Firehose for telemetry, and an S3
data lake (`raw/`, `trusted/`, `curated/`) with fast marts in DynamoDB and analytical marts in Athena. The design
is in [documents/adr/](../../documents/adr/README.md) (ADR-0003 to ADR-0006); the code so far covers TF-01, TF-02, TF-04, TF-05 and TF-06.

## Environment

The same Terraform code is deployed to **AWS Emulator** (local development and tests) and to **AWS** (Academy or
real) when needed: what changes is the target, not the resources
([ADR-0001](../../documents/adr/0001-deploy-with-terraform-on-aws-emulator-and-aws.md)). Each person keeps their own
Terraform state in their own S3 bucket (same ADR).

Two things to keep in mind:

- LocalStack is no longer the local target: its free Hobby plan has no API Gateway v2 (HTTP API), which
  ADR-0005 requires. AWS Emulator runs it end to end (skill `aws-emulator`).
- AWS Academy cannot create IAM roles and forces the use of `LabRole`.

## Layout and first deployment

```text
applications/platform/
├── bootstrap/   # per-person S3 bucket for Terraform state (its own state stays local)
├── envs/dev/    # where and how to deploy: provider, state backend, per-person inputs, the dev values of the stack
├── stack/       # what UrbanMove is: wires Cognito, API, bus and lake, and composes every service (services.tf)
└── modules/     # reusable building blocks (below), each with tests/ run by `terraform test`
```

`envs/dev` is the folder you run Terraform from. It builds the tags (its provider applies them as `default_tags`)
and calls `stack` once with the values of that environment. Another environment is a sibling of `envs/dev` with
its own values; the wiring stays in `stack`.

Nobody keeps UrbanMove deployed all the time: each person deploys to their own account or Academy session when
they need it, and destroys it afterwards (ADR-0001). So each person has **their own** state bucket, with S3
native locking (`use_lockfile`, Terraform >= 1.10, no DynamoDB table), named
`urbanmove-tfstate-<owner>-<account id>` because bucket names are global across AWS. `bootstrap` keeps its own
state in a local file: it creates that bucket, so it cannot store its state there. Resource names carry
`urbanmove-<owner>-<env>` and every resource is tagged `Project`, `Owner`, `Environment`, `ManagedBy`.

```sh
# 1. Once per account/session: create the state bucket
cp applications/platform/bootstrap/terraform.tfvars.example applications/platform/bootstrap/terraform.tfvars   # set owner
terraform -chdir=applications/platform/bootstrap init
terraform -chdir=applications/platform/bootstrap apply
terraform -chdir=applications/platform/bootstrap output -raw backend_hcl > applications/platform/envs/dev/backend.hcl

# 2. The environment
cp applications/platform/envs/dev/terraform.tfvars.example applications/platform/envs/dev/terraform.tfvars     # set owner
terraform -chdir=applications/platform/envs/dev init -backend-config=backend.hcl
terraform -chdir=applications/platform/envs/dev apply

# Clean up: dev first, then bootstrap
terraform -chdir=applications/platform/envs/dev destroy
terraform -chdir=applications/platform/bootstrap destroy
```

- **AWS Emulator:** `export AWS_ENDPOINT_URL=https://127.0.0.1:9297` (plus `AWS_CA_BUNDLE`, see the skill
  `aws-emulator`), `target = "emulator"`, `lab_role_name = null`, and uncomment the emulator lines of
  `backend.hcl`.
- **AWS Academy:** keep `lab_role_name = "LabRole"`; modules use it instead of creating roles. A new lab session
  may wipe the bucket: run the bootstrap again.
- **Secrets:** pass them as `TF_VAR_secrets='{"name"="value"}'`; they become SSM `SecureString` parameters
  under `/urbanmove/<owner>/<env>/`. Lambdas read them by name at runtime, so a secret never sits in code or in
  an environment variable in plain text. The same path holds `name-prefix` (not secret), for other stacks and the
  frontend build. `backend.hcl` and `terraform.tfvars` are git-ignored.

## Reusable modules

Every Lambda pattern of the registry has one module, so a new function is one `module` block fed from its
`applications/functions.json` entry. All Lambda modules take the same `function` object (name, handler, jar, memory,
timeout, concurrency, environment, extra IAM statements) and an optional `role_arn`: pass `LabRole` in AWS
Academy, or leave it null and the module creates a least-privilege role (logs + the statements given).

| Module | What it creates | Registry trigger |
| --- | --- | --- |
| `lambda_function` | Lambda (Java 21, optional SnapStart, JSON logs), published as a version behind the alias `live` + log group with retention + optional role. With `log_archive` set, a subscription filter copies every log line to a Firehose (the data lake, for audit). Base of the others. | - |
| `http_lambda` | Lambda + API Gateway v2 integration (payload 2.0, 29 s) + route + invoke permission. `allowed_roles` (x-roles) reaches the handler as `ALLOWED_ROLES`. | `http` |
| `event_bus` | The domain bus (`<prefix>-bus`) and an archive (7 days by default) to replay events into a fixed consumer. | - |
| `event_consumer` | EventBridge rule (by `detail-type`) -> encrypted SQS queue + DLQ -> Lambda with partial batch failures. Visibility timeout = 6x the function timeout. CloudWatch alarm on the first DLQ message (`alarm_actions`). | `sqs` |
| `scheduled_lambda` | Scheduled rule on the default bus -> Lambda. Rules need no IAM role, so it works in Academy. | `schedule` |
| `http_api` | The single HTTP API: `$default` stage with auto-deploy, stage-wide and per-route throttling, JSON access logs, CORS, Cognito JWT authorizer and the device-key Lambda authorizer. | `authorizer` |
| `dynamodb_table` | On-demand table, PITR, encryption, optional stream (outbox, TF-06) and TTL. | - |
| `outbox_pipe` | EventBridge Pipe from a table's stream to the bus: forwards only the event items, those that carry `outbox` (see "Outbox items" in `applications/README.md`), with an encrypted DLQ (14 days, because the stream keeps a record only 24 h), its alarm and a least-privilege role (or `LabRole`). | - |
| `mart_builder` | `dynamodb_table` (mart) + `event_consumer` whose Lambda may only write that mart (`MART_TABLE`). | `sqs` |
| `microservice` | One microservice (ADR-0008): its `dynamodb_table` and `outbox_pipe` when it owns a table, and one `event_consumer` per `implemented` `sqs` function of that service. | `sqs` |

**Device API key (TF-04).** HTTP APIs have no API keys or usage plans (those exist only in REST APIs), so the
per-device key of `POST /telemetry/readings` is a Lambda REQUEST authorizer (`telemetry-authorize-device`)
reading `x-api-key`, the header named in `documents/contracts/api.json` (cached 300 s, ADR-0005). That route is not
a Lambda: it is a `Kinesis-PutRecord` integration to the `telemetry` stream. It uses `authorization_type = "CUSTOM"` with `device_authorizer_id`. The tighter per-device
limit is a `route_throttling` entry. User, staff and admin routes use the Cognito `JWT` authorizer
(`jwt_authorizer_id`), which `stack` wires once TF-03 lands.

**Bus and consumers (TF-05).** `stack` creates the bus, an SNS topic `<prefix>-alarms` (optional email
subscription, `alarm_email`) that every DLQ alarm notifies, and, through `modules/microservice`, one `event_consumer` per `implemented` `sqs`
function of the registry: queue `<prefix>-<trigger.queue>`, rule on its `consumes`, `events:PutEvents` on the bus
when it `publishes`, jar at `applications/<service>/architecture/target/<service>.jar`. Mart builders (`data-platform-build-*`)
are left to TF-10 because they need their mart table (`mart_builder`); IAM from `uses` comes with the resources
it points to (service tables since TF-06; marts, buckets and Athena with TF-07/10).

**Service tables (TF-06).** Each owner declares its table in `applications/<service>/infrastructure/` and
`stack/services.tf` composes it (ADR-0008): `reservations` (GSI `by-user`), `maintenance-orders`
(GSI `by-status`) and `relocation-orders` (GSI `by-status`), each with TTL on `ttl` for its event items, a
`NEW_IMAGE` stream and its `outbox_pipe` to the bus.
Consumers of that service that `use` its table get its name (`TABLE_<NAME>`) and the IAM actions of their access level.

**SnapStart.** Java starts slowly, and SnapStart only works on published versions. So `lambda_function` publishes a
version on every deployment, the alias `live` points to it, and every trigger and permission uses the alias, never the
bare function. `snap_start` is on when `target = "aws"` and off on AWS Emulator, where it has not been checked. It has
no extra cost for Java. A new trigger must use `alias_arn` (or `invoke_arn`) and, in its permission, `alias_name`.

**Only queue consumers are wired today.** `stack` ignores an `implemented` function with any other trigger, and the
mart builders: the modules exist, but nothing calls them from `stack` yet. Wire its trigger before marking the first
HTTP function as `implemented`.

Not covered yet, on purpose: the `s3` trigger (TF-07), the `kinesis` trigger and the `Kinesis-PutRecord`
route (TF-09/TF-10), the `cognito` trigger (TF-03), the `scheduler` trigger (one schedule per reservation, created
by the Reservations Lambdas at runtime).

Check them without AWS: `terraform -chdir=applications/platform/modules/<module> init -backend=false` then
`terraform -chdir=applications/platform/modules/<module> test` (mock provider, nothing is created).

## Terraform does not list the Lambdas

Lambdas, their routes and their permissions are **not written by hand**: Terraform walks
`applications/functions.json`, the same file used by packaging and by the tables of `applications/README.md`. Adding a
function is adding an entry there; the Lambda, its trigger and its permission appear together, once `stack` wires that
type of trigger (today only `sqs`, see above). Only functions
with status `implemented` are deployed: `planned` ones have no code to upload yet. A sketch of how the registry
is read is in `.claude/skills/functions-registry/references/terraform.md`.

What each trigger type of the registry creates:

| Trigger (`trigger.type`) | AWS resource |
| --- | --- |
| `http` | API Gateway route to the Lambda |
| `authorizer` | API Gateway authorizer that validates the token once |
| `sqs` | SQS queue in front of the function, with its dead-letter queue (DLQ) and retries |
| `eventbridge` | event bus rule |
| `schedule` | scheduled rule (`rate(...)` or `cron(...)`) |
| `scheduler` | permission for EventBridge Scheduler to invoke the Lambda; the schedules are created at runtime |
| `kinesis` | event source mapping from the Kinesis stream |
| `cognito` | user pool Lambda trigger (e.g. `PostConfirmation`) |
| `invoke` | invoke permission for the calling service's Lambda only |
| `s3` | bucket notification to the function |
| `dynamodb-stream` | link to the table's stream |

The rest comes from the other fields of the registry: `uses` generates the function's IAM policy (least
privilege on its table, bucket or secret), `publishes` gives it permission to publish to the bus, and
`memoryMb`, `timeoutSeconds` and `reservedConcurrency` size the Lambda.

## What is deployed separately

Data is kept apart from compute on purpose: Lambdas are redeployed many times a day and the tables and the Data
Lake must survive that. The exact split into modules is still to be defined.

## Events and queues

Producers emit events to the bus and each consumer has its own queue with a DLQ, so if a consumer fails the
producer does not notice and the event is not lost. DLQ messages are redriven and any mart can be rebuilt from
the lake; `GET /analytics/system-health` reports failed events from CloudWatch and the DLQs. Since delivery is at least once,
every consumer is idempotent.

## Clean up

A section the statement requires (section 17). It is filled in at every real deployment and kept up to date:

| What | Status |
| --- | --- |
| Resources created | pending |
| Resources deleted | pending |
| Resources still active | pending |
| Expected cost (or why there is none) | pending |
| Measures to avoid exposing credentials | `*.tfvars` and `*.tfstate` outside the repo; credentials only through environment variables or `~/.aws/` |

## Pending

- **Terraform modules and variables**, with the real `init`, `plan` and `apply` commands, and what the outputs
  show.
- **Check AWS Emulator** for each service before its module: EventBridge Pipes, Scheduler, Kinesis
  (`Kinesis-PutRecord` integration), Firehose, Athena and Cognito triggers (ADR-0001).
- **Observability:** log groups with retention, dashboard and alarms, and which metric each one watches.
- **Scaling:** reserved concurrency and parallelism of the event functions.
- **Conscious simplifications:** what would be done differently in production (for example one role per
  function instead of `LabRole`).
