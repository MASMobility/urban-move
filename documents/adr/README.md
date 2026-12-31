# Architecture decisions (ADRs)

Each ADR records a problem, the alternatives, the decision and its consequences. They are created with the
`write-adr` skill. An ADR always states the current decision: if the decision changes, that ADR is edited, and git keeps the history.

| No. | Decision | Status | Date |
| --- | --- | --- | --- |
| [0001](0001-deploy-with-terraform-on-aws-emulator-and-aws.md) | Terraform on AWS Emulator and on AWS, each person with their own copy and state bucket | Accepted | 2026-10-24 (last changed 2026-12-30) |
| [0002](0002-use-one-lambda-per-handler.md) | One Lambda per handler, except the HTTP routes of Reservations and Rides, which run in containers on ECS Fargate | Proposed (in force until accepted: one Lambda per handler) | 2026-10-24 (last changed 2026-12-13) |
| [0003](0003-stateless-services-and-race-guards.md) | Stateless by default; a table only where a competing action must be refused or the answer cannot wait, and conflicts between services are compensated | Accepted (its last change waits for the team) | 2026-12-08 (last changed 2026-12-31) |
| [0004](0004-cognito-for-authentication.md) | Amazon Cognito instead of our own authentication | Accepted | 2026-12-08 |
| [0005](0005-one-http-api-with-device-authorizer.md) | One HTTP API (API Gateway v2); device keys checked by a Lambda authorizer | Accepted | 2026-12-09 (last changed 2026-12-31) |
| [0006](0006-outbox-event-carried-in-the-item.md) | Each event is written as its own item in the same transaction; the Pipe forwards it without code | Accepted | 2026-12-10 (last changed 2026-12-30) |
| [0007](0007-one-folder-per-service-with-hexagonal-architecture.md) | One folder per service under `applications/backend/services/`, each with a hexagonal architecture | Accepted | 2026-12-22 (last changed 2026-12-29) |
| [0008](0008-give-each-component-its-own-terraform.md) | Each microservice and the data lake have their own Terraform and their own state | Accepted | 2026-12-24 (last changed 2026-12-29) |
| [0009](0009-use-athena-instead-of-glue-jobs.md) | Events enter the data lake through Lambda, and Athena SQL (not AWS Glue jobs) turns them into Parquet | Accepted | 2026-12-13 (last changed 2026-12-30) |
| [0010](0010-use-sqs-instead-of-kinesis-for-telemetry.md) | Telemetry goes through SQS and the Telemetry service to the bus, without Kinesis or Firehose | Accepted | 2026-12-31 |

The contracts live in `documents/contracts/` (`api.json`, `events.json`, `events.schema.json`); when they change,
update the registry in the same change.
