---
name: functions-registry
description: "Maintains applications/backend/functions.json, the single registry of every UrbanMove Lambda (HTTP route, SQS/EventBridge/cron trigger, permissions, events it publishes and consumes), and the generated tables of applications/backend/README.md. Use it ALWAYS when you create, delete or rename a Lambda handler, or change its route, trigger, permissions or events, or touch Terraform or README content that depends on the registry."
---

# functions.json: the function registry

`applications/backend/functions.json` is the **single source** of which Lambdas exist. It feeds:

| Consumer | What it takes from the registry |
|---|---|
| Packaging (Maven) | which module and which handler each function has |
| Terraform (`infra/` of each component, through `applications/infra-core/modules/registry_functions`) | the Lambdas, their API Gateway routes, their triggers and their IAM (`uses`, `publishes`) |
| `applications/backend/README.md` | four generated tables: routes, event-driven functions, permissions, events |
| The course PDF | event contracts (who publishes, who consumes) and data ownership |

If code and registry drift apart, Terraform deploys something that is not there and the README lies. So the
registry changes **in the same change** as the code and is checked by a script.

## When to touch it

- A new handler, or a handler deleted, renamed or moved to another module.
- The method or route changes, the roles that may call it, or its trigger (SQS, EventBridge, cron...).
- The function starts or stops using a DynamoDB table, an S3 bucket or a secret.
- The function starts or stops publishing or consuming a domain event.
- Memory, timeout or reserved concurrency change.

If you doubt whether a change affects it, run `check`: it is cheap.

## Flow

1. Edit `applications/backend/functions.json` together with the code.
2. `node .claude/skills/functions-registry/scripts/functions.mjs sync`
   validates the registry and regenerates the blocks of `applications/backend/README.md`. If there are errors it writes nothing.
3. `node .claude/skills/functions-registry/scripts/functions.mjs check`
   must end with `OK` (exit 0). CI runs it.
4. Commit code, `functions.json` and README together.

The blocks between `<!-- functions:...:start -->` and `<!-- functions:...:end -->` are written by the script:
**do not edit them by hand**. If one is missing, `sync` appends a "Functions" section to the README the first
time. Everything else in the README is own text and is never touched.

## From `planned` to `implemented`

The registry can be written before the code: a `planned` function documents the design (routes, permissions,
events) and already appears in the tables with status "planned". When you create its handler, remove the
`status` field (or set `implemented`); the validator warns if the file already exists and the function is still
`planned`. Terraform and packaging only deploy `implemented` functions.

## Conventions the validator enforces

- One Maven module per microservice: `applications/backend/services/<service>/architecture/`. A function lives in the module of its service.
- A Lambda that belongs to no microservice (a step of the data lake, a mart builder) has no `service` and its own module
  with its name: `applications/backend/data-lake/architecture/<name>/` or `applications/backend/data-marts/architecture/<name>/`.
- Handlers are in `src/main/java/...`, in the package `adapters.in` (ADR-0007; the validator checks it), and their class ends in `Handler` (`CreateReservationHandler`).
  Any `*Handler.java` that is not in the registry is an error: that is how code never goes unregistered.
- `name` = `<service>-<action>` (or `<action>` without a service: `ingest-events`) in kebab-case (max 32, because AWS allows 64 with the `urbanmove-<env>-` prefix): `reservations-create`.
- One function per handler and one function per route (method + path).

## Schema of each function

| Field | Required | Value |
|---|---|---|
| `name` | yes | `<service>-<action>`, or `<action>` without a service; kebab-case, unique |
| `service` | no | owning microservice; matches the module of `entry`. Leave it out for an independent Lambda |
| `status` | no | `planned` (designed, no handler yet) or `implemented` (default). Only `implemented` requires `entry` to exist |
| `description` | yes | one sentence; it appears in the README tables |
| `entry` | yes | handler source, relative to `applications/backend/`: `services/<service>/architecture/src/main/java/<package>/<Class>.java`, or `data-lake/architecture/<name>/src/main/java/...` or `data-marts/architecture/<name>/src/main/java/...` without a service |
| `handler` | yes | `package.Class::method`; must match `entry` |
| `trigger` | yes | see below |
| `auth` | HTTP only | list of Cognito groups `users`, `staff`, `admin`, or `["public"]` (the `x-roles` of the operation in `documents/contracts/api.json`) |
| `uses` | no | `[{ "kind": "dynamodb"\|"s3"\|"secret"\|"sqs"\|"cloudwatch"\|"cognito"\|"kinesis"\|"scheduler"\|"athena"\|"lambda"\|"sns"\|"aurora"\|"neptune", "name": "kebab", "access": "read"\|"write"\|"readwrite" }]`. An `s3` use can add `"prefix": "raw/events/"`: its IAM permission then covers only that folder. A mart has the kind of the database it lives in (`applications/backend/data-marts/README.md`): `aurora` (`fleet-mart`), `dynamodb` (`bookings-mart`), `neptune` (`rides-mart`) or `athena` (`maintenance-mart`). `athena` with the name `curated-events` is the data lake |
| `publishes` | no | domain events it emits (PascalCase: `VehicleReserved`) |
| `consumes` | sqs/eventbridge/kinesis | events it handles; required with those triggers (except a queue with `route`), forbidden otherwise |
| `memoryMb`, `timeoutSeconds`, `reservedConcurrency` | no | integers; if missing, Terraform uses its defaults |

Triggers (`trigger.type`):

| Type | Fields | What for |
|---|---|---|
| `http` | `method`, `path` | API Gateway; `path` with parameters `{id}` |
| `authorizer` | — | API Gateway Lambda authorizer (validates the token once) |
| `sqs` | `queue`, `route?`, `retentionDays?`, batch fields? | consumer of a queue (the queue comes with its DLQ). With `route` (`POST /telemetry/readings`), API Gateway fills the queue instead of the bus, so there is no `consumes`. `retentionDays` (1-14, 4 by default) is how long a message waits |
| `eventbridge` | — | rule on the events of `consumes` |
| `schedule` | `expression` | `rate(1 minute)` or `cron(...)` |
| `scheduler` | — | one-time EventBridge Scheduler schedules created at runtime (e.g. one per reservation) |
| `invoke` | — | direct call from another Lambda (the caller lists it in `uses` as `lambda`) |
| `kinesis` | `stream` | consumer of a Kinesis stream (telemetry) |
| `cognito` | `event` | Cognito user pool trigger: `PreSignUp`, `PostConfirmation`, `PreTokenGeneration`, `PostAuthentication` |
| `dynamodb-stream` | `table` | changes of a table |
| `s3` | `bucket`, `prefix?`, batch fields? | new objects in the Data Lake; they reach the function through a queue with its DLQ |

The batch fields are optional and go to the queue reader: `batchSize` (events per call, 1-10000), `batchWindowSeconds`
(how long to wait to fill a batch, 0-300; at least 1 if `batchSize` is above 10) and `maxConcurrency` (2-1000).

A field that is not in these tables is an error (it catches typos). To add a new field, change it at the same
time in `scripts/functions.mjs` (validation and tables), in `scripts/functions.test.mjs` and here.

## Example

```json
{
  "name": "reservations-create",
  "service": "reservations",
  "description": "Creates a reservation on an available resource.",
  "entry": "services/reservations/architecture/src/main/java/com/urbanmove/reservations/adapters/in/CreateReservationHandler.java",
  "handler": "com.urbanmove.reservations.adapters.in.CreateReservationHandler::handleRequest",
  "trigger": { "type": "http", "method": "POST", "path": "/reservations" },
  "auth": ["users"],
  "uses": [{ "kind": "dynamodb", "name": "reservations", "access": "readwrite" }],
  "publishes": ["VehicleReserved"]
}
```

An event-driven function (queue consumer, no `auth`):

```json
{
  "name": "history-record",
  "service": "history",
  "description": "Stores every domain event in the history.",
  "entry": "services/history/architecture/src/main/java/com/urbanmove/history/adapters/in/RecordEventHandler.java",
  "handler": "com.urbanmove.history.adapters.in.RecordEventHandler::handleRequest",
  "trigger": { "type": "sqs", "queue": "history-events" },
  "consumes": ["VehicleReserved", "ReservationExpired", "RideFinished"],
  "uses": [{ "kind": "dynamodb", "name": "history", "access": "write" }]
}
```

## Rules for the agent

- Read the handler before filling `uses`, `publishes` and `consumes`: they must reflect what the code does,
  not what you think it does. Least privilege: `read` if it only reads.
- Event names are those of `documents/contracts/events.json` (`UserRegistered`, `RideFinished`...). A warning
  "consumes X but no function publishes it" is almost always a typo or a missing function.
- Do not invent the `description`: summarize what the handler does.
- To read the registry from Terraform and for the AWS Academy limitations, see `references/terraform.md`.
