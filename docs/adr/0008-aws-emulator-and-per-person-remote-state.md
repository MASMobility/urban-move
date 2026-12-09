# ADR-0008: AWS Emulator as the local target, and Terraform state in a per-person S3 bucket

- **Status:** Accepted
- **Date:** 2026-12-09
- **Amends:** [ADR-0001](0001-define-infrastructure-with-terraform-on-localstack-and-aws.md) (local target), [ADR-0002](0002-keep-terraform-state-local-per-person.md) (where the state lives)
- **Related:** [ADR-0007](0007-one-http-api-with-device-authorizer.md)

ADR-0001 keeps its decision (one Terraform for a local emulator and for AWS), but the local target is **AWS Emulator** instead of LocalStack. ADR-0002 keeps its decision (each person has their own state, nothing shared), but that state lives in a **per-person S3 bucket with native locking**, created by `infrastructure/bootstrap`, instead of a local file.

## Context and problem

ADR-0001 named LocalStack and recorded a risk: if the team's plan lacked API Gateway v2, the HTTP API would not run locally. That risk materialised: LocalStack's free Hobby plan excludes HTTP API, which ADR-0007 requires. ADR-0002 chose a local state file, but TF-01 already created a per-person state bucket, and the team needs remote state with locking. The records no longer describe what the code does.

## Decision drivers

- The edge chosen in ADR-0007 (HTTP API, JWT authorizer, Lambda REQUEST authorizer, throttling) must run on a laptop.
- No paid plan or per-person token for the local target.
- State that survives a lost laptop and cannot be applied twice at once, without shared infrastructure between people.

## Considered options

1. **LocalStack Student or a paid plan.** Covers HTTP API, but needs a verified GitHub Education account or money for every member.
2. **AWS Emulator.** Free, runs both API Gateway flavours end to end (checked on 1.0.1168, 2026-12-09). Chosen.
3. **Local state file (ADR-0002 as written).** Simplest, but lost with the laptop and without locking.
4. **Per-person S3 state bucket with native lockfile.** Chosen: same isolation as ADR-0002, with durability and locking.

## Decision outcome

- The local target of ADR-0001 is AWS Emulator (skill `aws-emulator`). LocalStack is no longer required, and nobody needs `LOCALSTACK_AUTH_TOKEN`.
- `infrastructure/bootstrap` creates one state bucket per person (S3 native lockfile); `infrastructure/envs/dev` uses it through `backend.hcl`. State is still never shared between people and never committed.

## Consequences

- Good: the full edge of ADR-0007 is testable locally at no cost.
- Good: state survives a lost laptop, and two terminals of the same person cannot apply at once.
- Bad: AWS Emulator is newer than LocalStack; each service the design uses (EventBridge Pipes, Scheduler, Kinesis, Firehose, Athena, Cognito) is checked on it before its Terraform module is written.
- Bad: the bootstrap stack must be applied once per person before `envs/dev`.
- Neutral: AWS Academy sessions still cannot create IAM roles; `LabRole` is used there.

## Confirmation

- `infrastructure/envs/dev` plans and applies against AWS Emulator with the same code used for AWS.
- `.gitignore` still ignores `*.tfstate` and `*.tfvars`; `backend.hcl` is per person.
