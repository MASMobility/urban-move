# infra-core — deployment with Terraform

All the infrastructure is **serverless** and is defined with Terraform: one HTTP API (API Gateway v2) with a
Cognito JWT authorizer, Lambda for every service, an EventBridge bus with one SQS queue and DLQ per consumer,
three DynamoDB tables (Reservations, Maintenance orders, Relocation orders) whose streams publish through
EventBridge Pipes, EventBridge Scheduler for reservation expiry, Kinesis and Firehose for telemetry, and an S3
data lake (`raw/`, `trusted/`, `curated/`) with fast marts in DynamoDB and analytical marts in Athena. The design
is in [documents/adr/](../../documents/adr/README.md) (ADR-0003 to ADR-0009).

This folder holds only what everybody shares. Each microservice and the data lake have their own Terraform, in a folder
`infra/` next to their code, and are deployed one by one
([ADR-0008](../../documents/adr/0008-give-each-component-its-own-terraform.md)). This README explains how to deploy all of them.

## Environment

The same Terraform code is deployed to **AWS Emulator** (local development and tests) and to **AWS** (Academy or
real) when needed: what changes is the target, not the resources
([ADR-0001](../../documents/adr/0001-deploy-with-terraform-on-aws-emulator-and-aws.md)). Each person keeps their own
Terraform state in their own S3 bucket (same ADR).

Two things to keep in mind:

- LocalStack is no longer the local target: its free Hobby plan has no API Gateway v2 (HTTP API), which
  ADR-0005 requires. AWS Emulator runs it end to end (skill `aws-emulator`).
- AWS Emulator **does not run Java Lambdas** (only Python and Node, checked on 1.0.1222). It creates them, with their
  queues, permissions and triggers, but every call fails. The Java code is tested from outside, against the real
  resources of the emulator: see "Integration test of the data lake" in `applications/backend/README.md`.
- AWS Academy cannot create IAM roles and forces the use of `LabRole`.

## What is deployed, and from where

| Folder | What it creates | State file |
| --- | --- | --- |
| `infra-core/bootstrap/` | The S3 bucket that keeps the other states. Once per person. | local, in the folder |
| `infra-core/envs/dev/` | What is shared: bus, HTTP API, Cognito user pool, AppSync API of the dashboard (only on AWS), alarms topic, secrets and the bucket of the jars. | `dev/terraform.tfstate` |
| `backend/data-lake/infra/` | The lake (bucket, catalog, Athena workgroup) and its three Lambdas. | `dev/data-lake.tfstate` |
| `backend/services/<service>/infra/` | The table of the service, if it has one, its Pipe to the bus and its Lambdas. Today `identity`, `reservations`, `maintenance-orders` and `relocation-orders`. | `dev/<service>.tfstate` |

The view `Deployment` of [documents/architecture](../../documents/architecture/README.md) draws this table.

Every folder of the table is deployed with its own `apply` and has its own state, so changing Reservations cannot touch
the data lake.

```text
applications/infra-core/
├── shared.tfvars.example   # who deploys and where: the same file for every folder of the table
├── backend.hcl.example     # your state bucket: the same file for every folder except bootstrap
├── bootstrap/              # per-person S3 bucket for Terraform state
├── envs/dev/               # provider, state and the dev values of the stack
├── stack/                  # what is shared, built from the modules
└── modules/                # reusable building blocks (below), used by infra-core and by every infra/
```

`envs/dev` builds the tags (its provider applies them as `default_tags`) and calls `stack` once with the values of that
environment. Another environment is a sibling of `envs/dev` with its own values.

**How a component finds what is shared.** `stack/shared.tf` publishes the names of the bus, the alarms topic, the bucket of
the jars and the execution role, and the ids of the API and the user pool, in one SSM parameter, `/urbanmove/<env>/infra-core`. The module `shared_context`
reads it. No component reads the state of another one, and if `infra-core` is not deployed yet its `plan` stops because
the parameter does not exist.

## First deployment

Nobody keeps UrbanMove deployed all the time: each person deploys to their own account or Academy session when
they need it, and destroys it afterwards (ADR-0001). So each person has **their own** state bucket, with S3
native locking (`use_lockfile`, Terraform >= 1.10, no DynamoDB table), named
`urbanmove-tfstate-<owner>-<account id>` because bucket names are global across AWS. `bootstrap` keeps its own
state in a local file: it creates that bucket, so it cannot store its state there. Resource names carry
`urbanmove-<env>`, without the owner because each account has one copy, and every resource is tagged `Project`, `Owner`,
`Environment`, `ManagedBy` and, in a component, `Component`.

Run everything from the root of the repository, in Bash (Git Bash on Windows):

```sh
core="$PWD/applications/infra-core"
backend="$PWD/applications/backend"

# 1. Once per account/session: create the state bucket
cp "$core/shared.tfvars.example" "$core/shared.tfvars"                     # set owner and target
terraform -chdir="$core/bootstrap" init
terraform -chdir="$core/bootstrap" apply -var-file="$core/shared.tfvars"
terraform -chdir="$core/bootstrap" output -raw backend_hcl > "$core/backend.hcl"

# 2. The jars that Terraform uploads
(cd "$backend" && ./mvnw package)

# 3. What is shared, always first
cp "$core/envs/dev/terraform.tfvars.example" "$core/envs/dev/terraform.tfvars"   # role, secrets, alarm email
terraform -chdir="$core/envs/dev" init -backend-config="$core/backend.hcl"
terraform -chdir="$core/envs/dev" apply -var-file="$core/shared.tfvars"

# 4. The components, in any order, or only the one you need
for component in "$backend/data-lake" "$backend"/services/*/; do
  [ -d "$component/infra" ] || continue
  terraform -chdir="$component/infra" init -backend-config="$core/backend.hcl"
  terraform -chdir="$component/infra" apply -var-file="$core/shared.tfvars"
done
```

To clean up, go in the opposite order. The components need the shared parameter to be destroyed too, so `envs/dev` goes
after all of them:

```sh
for component in "$backend/data-lake" "$backend"/services/*/; do
  [ -d "$component/infra" ] || continue
  terraform -chdir="$component/infra" destroy -var-file="$core/shared.tfvars"
done
terraform -chdir="$core/envs/dev" destroy -var-file="$core/shared.tfvars"
terraform -chdir="$core/bootstrap" destroy -var-file="$core/shared.tfvars"
```

- **`backend.hcl` must not contain `key`.** Each folder sets its own `key` in `versions.tf`, and a `key` in `backend.hcl`
  would win: every component would then share one state and delete what the others created.
- **AWS Emulator:** `export AWS_ENDPOINT_URL=https://127.0.0.1:9297` (plus `AWS_CA_BUNDLE`, see the skill
  `aws-emulator`), `target = "emulator"` in `shared.tfvars`, `lab_role_name = null` in `envs/dev/terraform.tfvars`, and uncomment the emulator lines of
  `backend.hcl`.
- **The jars come first.** Terraform reads them even for a `plan`, so it stops if they do not exist. They travel through the bucket `<prefix>-packages-<account id>`, because a direct upload to Lambda has a size
  limit (50 MB on AWS, less on the emulator).
- **AWS Academy:** keep `lab_role_name = "LabRole"`; modules use it instead of creating roles. A new lab session
  may wipe the bucket: run the bootstrap again.
- **Secrets:** pass them as `TF_VAR_secrets='{"name"="value"}'`; they become SSM `SecureString` parameters
  under `/urbanmove/<env>/`. Lambdas read them by name at runtime, so a secret never sits in code or in
  an environment variable in plain text. The same path holds `name-prefix` (not secret), for other stacks and the
  frontend build. `backend.hcl`, `shared.tfvars` and `terraform.tfvars` are git-ignored.
- **The admin:** before step 4, copy `terraform.tfvars.example` to `terraform.tfvars` in `services/identity/infra/` and set
  `admin_email`. Sign up with that email right after deploying, and never confirm a code that you did not ask for: somebody else
  may have signed up with your email and their own password (ADR-0004).

## Reusable modules

Every Lambda pattern of the registry has one module, so a new function is one `module` block fed from its
`applications/backend/functions.json` entry. All Lambda modules take the same `function` object (name, handler, jar, memory,
timeout, concurrency, environment, extra IAM statements) and an optional `role_arn`: pass `LabRole` in AWS
Academy, or leave it null and the module creates a least-privilege role (logs + the statements given).

| Module | What it creates | Registry trigger |
| --- | --- | --- |
| `lambda_function` | Lambda (Java 21, optional SnapStart, JSON logs), published as a version behind the alias `live` + log group with retention + optional role. With `log_archive` set, a subscription filter copies every log line to a Firehose (the data lake, for audit). Base of the others. | - |
| `http_lambda` | Lambda + API Gateway v2 integration (payload 2.0, 29 s) + route + invoke permission. `allowed_roles` (x-roles) reaches the handler as `ALLOWED_ROLES`. | `http` |
| `event_bus` | The domain bus (`<prefix>-bus`) and an archive (7 days by default) to replay events into a fixed consumer. | - |
| `queue_consumer` | Encrypted SQS queue + DLQ -> Lambda with partial batch failures. Visibility timeout = 6x the function timeout plus the batch window. CloudWatch alarm on the first DLQ message (`alarm_actions`). Base of the next two. | - |
| `event_consumer` | EventBridge rule (by `detail-type`) -> `queue_consumer`. | `sqs` |
| `object_consumer` | `queue_consumer` whose queue accepts messages only from one S3 bucket. The bucket notification is in `data-lake/infra`, because a bucket can only have one. | `s3` |
| `scheduled_lambda` | Scheduled rule on the default bus -> Lambda, with an alarm when a run fails in its 3 attempts. Rules need no IAM role, so it works in Academy. | `schedule` |
| `http_api` | The single HTTP API: `$default` stage with auto-deploy, stage-wide and per-route throttling, JSON access logs, CORS, Cognito JWT authorizer and the device-key Lambda authorizer. | `authorizer` |
| `dashboard` | AppSync GraphQL API of the dashboard: Cognito groups `staff` and `admin`, queries answered by the HTTP API, and a rule that publishes the vehicle events of the bus to the open subscriptions, with an alarm. | - |
| `user_pool` | Cognito user pool: email sign-up, mandatory TOTP MFA, the groups `users`, `staff` and `admin`, the attributes `custom:notificationsEnabled` and `custom:pushEndpoint` (they can never be renamed or removed), and the app client (ADR-0004). | - |
| `dynamodb_table` | On-demand table, PITR, encryption, optional stream (outbox, TF-06) and TTL. | - |
| `outbox_pipe` | EventBridge Pipe from a table's stream to the bus: forwards only the event items, those that carry `outbox` (see `documents/data-model.md`), with an encrypted DLQ (14 days, because the stream keeps a record only 24 h), its alarm and a least-privilege role (or `LabRole`). | - |
| `service_table` | `dynamodb_table` + `outbox_pipe`: the table of a service with TTL on `ttl`, the stream `NEW_IMAGE` and its Pipe to the bus. | - |
| `registry_functions` | Every `implemented` Lambda of one folder of the backend, with its jar, permissions and trigger, read from `functions.json`. Each `infra/` calls it once. | `http`, `sqs`, `s3`, `schedule`, `cognito`, `invoke` |
| `shared_context` | Nothing: it reads what `infra-core` published (bus, alarms, role, bucket of the jars, API, user pool). | - |
| `mart_builder` | `dynamodb_table` (mart) + `event_consumer` whose Lambda may only write that mart (`MART_TABLE`). | `sqs` |

**Device API key (TF-04).** HTTP APIs have no API keys or usage plans (those exist only in REST APIs), so the
per-device key of `POST /telemetry/readings` is a Lambda REQUEST authorizer (`telemetry-authorize-device`)
reading `x-api-key`, the header named in `documents/contracts/api.json` (cached 300 s, ADR-0005). That route is not
a Lambda: it is a `Kinesis-PutRecord` integration to the `telemetry` stream. It uses `authorization_type = "CUSTOM"` with `device_authorizer_id`. The tighter per-device
limit is a `route_throttling` entry. User, staff and admin routes use the Cognito `JWT` authorizer
(`jwt_authorizer_id`), which `stack` wires to the user pool.

The data lake has a module of its own, `applications/backend/data-lake/infra/modules/data_lake`, because nobody else uses it:
bucket (encrypted, private, HTTPS only, versioned, with expiry of query results and replaced files), Glue database with
`trusted_events` and `curated_events`, and an Athena workgroup with a limit of GB per query. Reasons:
[ADR-0009](../../documents/adr/0009-use-athena-instead-of-glue-jobs.md).

**Dashboard.** `stack/dashboard.tf` creates it when `dashboard` is on, which `envs/dev` does with `target = "aws"`. The path of
an event is bus, rule, mutation, open screens, without any Lambda. `modules/dashboard/activity.tf` lists the events
that are shown. Its queries fail until the Lambdas of Operational analytics exist; the live events do not need them.
`terraform output dashboard_graphql_url` gives the URL. Reasons: [ADR-0005](../../documents/adr/0005-one-http-api-with-device-authorizer.md).

**Bus and consumers (TF-05).** `stack` creates the bus and an SNS topic `<prefix>-alarms` (optional email
subscription, `alarm_email`) that every DLQ alarm notifies. `registry_functions` creates one `event_consumer` per `implemented`
`sqs` function: queue `<prefix>-<trigger.queue>`, rule on its `consumes`, `events:PutEvents` on the bus
when it `publishes`, jar in the `target/` folder of the module that its `entry` names. Mart builders (`build-*`)
are left to TF-10 because they need their mart table (`mart_builder`).

**Permissions (`modules/registry_functions/permissions.tf`).** The environment variables and the IAM policy of each function
come from its `uses`: the actions of its `access` on that table, on that folder (`prefix`) of the bucket, on the catalog and
workgroup of Athena, or on that Lambda. A function only gets a table if its component passes it in `tables`, so a service
cannot get permission on the table of another one. A `uses` that points to a mart has no effect until TF-10 creates the
marts.

**Data lake (TF-07).** `data-lake/infra/lake.tf` creates the lake and the notification from S3 to the queue of
`validate-events`. In `data-lake/infra/main.tf`, `settings` says when a day is rebuilt; in `lake.tf`, `first_day` is the first
day that Athena looks for in `trusted/`. On the emulator `https_only` is off, because its Athena reaches S3 without HTTPS.
`terraform output data_lake` gives the names to query it. With `force_destroy`, `destroy` deletes the lake **with its
data**: it is on in `dev` so nothing stays active after a demo (§17), and it must be off wherever the history matters.

**Service tables (TF-06).** Each owner creates its own in its `infra/main.tf`: `reservations` (GSI `by-user`),
`maintenance-orders` (GSI `by-status`) and `relocation-orders` (GSI `by-status`). Its functions that `use` it get its name
(`TABLE_<NAME>`) and the IAM actions of their access level.

**SnapStart.** Java starts slowly, and SnapStart only works on published versions. So `lambda_function` publishes a
version on every deployment, the alias `live` points to it, and every trigger and permission uses the alias, never the
bare function. `snap_start` is on when `target = "aws"` and off on AWS Emulator, where it has not been checked. It has
no extra cost for Java. A new trigger must use `alias_arn` (or `invoke_arn`) and, in its permission, `alias_name`.

**Wired today: `http`, `sqs`, `s3`, `schedule`, `cognito` and `invoke`.** `registry_functions` ignores an `implemented` function with any
other trigger, and the mart builders. An `http` function gets its route from its `trigger`, and `routes.tf` decides who
enters from its `auth`: `public` needs no token, and any other value goes through the Cognito authorizer and reaches the
Lambda as `ALLOWED_ROLES`. A test compares the public routes with `documents/contracts/api.json`.

The user pool belongs to infra-core and its `cognito` Lambda to Identity, which is deployed later. `stack/users.tf` breaks the
circle with the fixed name of that Lambda. Until Identity is deployed, confirming an account fails.

Not covered yet, on purpose: the `kinesis` trigger and the `Kinesis-PutRecord`
route with the telemetry of the lake (TF-09/TF-10), the `scheduler` trigger (one schedule per reservation, created
by the Reservations Lambdas at runtime).

Check them without AWS (mock provider, nothing is created): `terraform -chdir=<folder> init -backend=false` and then
`terraform -chdir=<folder> test`. There are tests in every module except `shared_context`, in `stack` and in
`backend/data-lake/infra`. The ones of `registry_functions` and `data-lake/infra` check the wiring and the permissions of the
real registry, and need the jars built.

## Adding a component

1. Copy the `infra/` of `reservations` (the table module is only for services that own one, ADR-0003).
2. Change `Component` and `folder` in `main.tf`, and `key` in `versions.tf`. **Two folders with the same `key` would
   overwrite each other.**
3. Mark its functions as `implemented` in `functions.json`.

A service whose functions are `implemented` but has no `infra/` is not deployed, and nothing warns about it.

## Terraform does not list the Lambdas

Lambdas, their routes and their permissions are **not written by hand**: Terraform walks
`applications/backend/functions.json`, the same file used by packaging and by the tables of `applications/backend/README.md`. Adding a
function is adding an entry there; the Lambda, its trigger and its permission appear together in the `infra/` of its folder,
once `registry_functions` wires that type of trigger (see above). Only functions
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
| `invoke` | only the Lambda; the caller gets permission from its own `uses` |
| `s3` | bucket notification to an SQS queue in front of the function, with its DLQ |
| `dynamodb-stream` | link to the table's stream |

The rest comes from the other fields of the registry: `uses` generates the function's IAM policy (least
privilege on its table, bucket or secret), `publishes` gives it permission to publish to the bus, and
`memoryMb`, `timeoutSeconds` and `reservedConcurrency` size the Lambda.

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

- **Deploy with one state per component** on the emulator and on AWS: so far it is only checked with mocks.
- **Check AWS Emulator** for each service before its module: Scheduler, Kinesis (`Kinesis-PutRecord` integration),
  Firehose and Cognito triggers (ADR-0001). Pipes, Glue and Athena are checked.
- **Run the lake on AWS once**, in Academy too: it has only run on the emulator.
- **Observability:** log groups with retention, dashboard and alarms, and which metric each one watches.
- **Scaling:** reserved concurrency and parallelism of the event functions.
- **Conscious simplifications:** what would be done differently in production (for example one role per
  function instead of `LabRole`).
