# ADR-0001: Terraform on AWS Emulator and on AWS, each person with their own copy and state bucket

- **Status:** Accepted
- **Date:** 2026-10-24
- **Last changed:** 2026-12-30
- **Decided by:** UrbanMove team
- **Related:** [ADR-0005](0005-one-http-api-with-device-authorizer.md),
  [ADR-0008](0008-give-each-component-its-own-terraform.md) (one state per component inside that bucket), `applications/infra-core/README.md`

## Problem

The project must be developed and tested without depending on the cloud and, when needed, deployed to AWS
(Academy or real) without rewriting the infrastructure. AWS Academy limits sessions and cannot create IAM roles
(only `LabRole`). Three people deploy the same infrastructure, and the Terraform state (`*.tfstate`) cannot go to
git: it holds identifiers and possibly secrets. Two questions follow: where the infrastructure runs, and where
each deployment's state lives.

## Alternatives

### Where it runs

#### A. Terraform, the same code on a local emulator and on AWS
- **Pros:** development and tests spend no Academy time or money; one infrastructure code for both targets,
  reproducible by anyone who clones the repo; fits the local version the assignment asks for.
- **Cons:** two targets to keep working.

#### B. AWS Academy only
- **Pros:** a real cloud and no emulator to maintain.
- **Cons:** sessions expire, IAM roles cannot be created and every test spends lab time.

#### C. Real AWS only (own account)
- **Pros:** no Academy limits and one IAM role per function.
- **Cons:** may cost money (card and budget to watch), and resources must be cleaned up to meet section 17 of
  the assignment.

### Which local emulator

#### D. LocalStack
- **Pros:** the best known; the assignment names it.
- **Cons:** every person needs an account and a token, and the free Hobby plan has no API Gateway v2 (HTTP API),
  which ADR-0005 requires. The Student plan has it, but needs a verified GitHub Education account per person.

#### E. AWS Emulator
- **Pros:** free, no account or token, and runs both API Gateway flavours end to end (checked on 1.0.1168,
  2026-12-09).
- **Cons:** newer than LocalStack, so each service the design uses must be checked on it.

### Where the state lives

#### F. A local state file per person
- **Pros:** the simplest, nothing to create first.
- **Cons:** lost with the laptop, and two terminals can apply at once.

#### G. One S3 state bucket per person, with native locking
- **Pros:** survives a lost laptop, and S3 locks the state so it cannot be applied twice at once.
- **Cons:** the bucket must be created once per person before anything else.

#### H. One shared state bucket, or HCP Terraform
- **Pros:** everyone sees the same deployment.
- **Cons:** Academy credentials belong to one person and expire with the session, so sharing needs coordination;
  HCP Terraform adds an external account per person.

## Decision

Terraform is the only definition of the infrastructure, and the same code deploys to **AWS Emulator**
(`target = "emulator"`) and to **AWS** (`target = "aws"`): only the provider configuration and SnapStart (on only on
AWS) change. Each person deploys their own copy on demand, in their own account, and destroys it afterwards. Its state
lives in that person's own **S3 bucket with native locking**, created once by `applications/infra-core/bootstrap`. State is
never shared between people and never committed.

Resource names carry only the environment (`urbanmove-<env>-...`). They also had the person's handle, but each account has one
copy, so it separated nothing: what needs separating in one account is the environments. The handle stays in the `Owner` tag
and in the name of the state bucket.

## Consequences

- **Good:** development and tests without the cloud and at no cost; the infrastructure is reproducible from the
  repository; the AWS dependency is isolated in Terraform; state survives a lost laptop and cannot be applied
  twice at once; nothing to coordinate between people.
- **Bad:** two targets to keep working; the bootstrap must be applied once per person before `envs/dev`; there is
  no shared environment that everyone sees. A shared one (for example a stable demo) changes this ADR.
- **Bad:** two people cannot deploy the same environment to one account, because the names would clash.
- **Risks and how they are watched:** AWS Emulator may not cover a service yet. Each one the design uses
  (EventBridge Pipes, Scheduler, Kinesis, Firehose, Athena, Cognito, Aurora, Neptune) is checked on it before its Terraform module
  is written. It creates Java Lambdas but does not run them, so Java is covered by unit tests and by `LakePipelineIT`,
  and needs one check on AWS. Academy cannot create IAM roles, so every function uses `LabRole` there.

## Where it shows in the code

- `applications/infra-core/bootstrap`: the per-person state bucket. Its own state stays local, because it creates the
  bucket.
- `applications/infra-core/envs/dev` and every `infra/` of the backend: the provider for each target, `backend "s3"` with
  the `key` of its state and the bucket of each person's `backend.hcl`.
- `applications/infra-core/shared.tfvars.example`: the `owner` handle of the `Owner` tag, the region and the
  target, the same for all of them.
- `.gitignore`: ignores `*.tfstate`, `*.tfvars` and `backend.hcl`.
- `applications/backend/functions.json`: what Terraform walks to create the Lambdas, the same on both targets.
