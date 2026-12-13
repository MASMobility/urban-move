# Architecture decisions (ADRs)

Each ADR records a problem, the alternatives, the decision and its consequences. They are created with the
`write-adr` skill. Once accepted, an ADR is not rewritten: if the decision changes, another one is created that
supersedes it.

| No. | Decision | Status | Date |
| --- | --- | --- | --- |
| [0001](0001-define-infrastructure-with-terraform-on-localstack-and-aws.md) | Define the infrastructure with Terraform and test it locally on LocalStack before AWS | Amended by 0008 | 2026-10-24 |
| [0002](0002-keep-terraform-state-local-per-person.md) | Each person keeps the Terraform state locally | Amended by 0008 | 2026-10-24 |
| [0003](0003-use-one-lambda-per-handler.md) | One Lambda per handler | Accepted | 2026-10-24 |
| [0004](0004-stateless-services-by-default.md) | Stateless services by default; a table only where a competing action must be refused | Accepted | 2026-12-08 |
| [0005](0005-race-guards-and-compensation.md) | Each race is guarded by the service that owns it; cross-service conflicts are fixed by compensation | Accepted | 2026-12-08 |
| [0006](0006-cognito-for-authentication.md) | Amazon Cognito instead of our own authentication | Accepted | 2026-12-08 |
| [0007](0007-one-http-api-with-device-authorizer.md) | One HTTP API (API Gateway v2); device keys checked by a Lambda authorizer | Accepted | 2026-12-09 |
| [0008](0008-aws-emulator-and-per-person-remote-state.md) | AWS Emulator as the local target, and Terraform state in a per-person S3 bucket | Accepted | 2026-12-09 |
| [0009](0009-outbox-event-carried-in-the-item.md) | The outbox event travels in the item; the Pipe forwards it without code | Accepted | 2026-12-10 |

The contracts live in `docs/contracts/` (`api.json`, `events.json`, `events.schema.json`); when they change,
update the registry in the same change.
