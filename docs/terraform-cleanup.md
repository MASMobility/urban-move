# Terraform clean-up plan

Temporary working document: tick the tasks as they are done, and delete this file when the list is finished.

**Goal:** the Terraform code explains itself, without comments, and **nothing changes in AWS**. A reader who is new
to Terraform should be able to follow `envs/dev` from the file names, the variable names and the `description` fields.

## Setup on a new computer

1. Install Git, Node.js, Python and the AWS CLI with the versions in the root [README](../README.md), and
   **Terraform 1.10 or newer** (`versions.tf` requires it).
2. Clone and go to `develop`:
   ```bash
   git clone https://github.com/MASMobility/urban-move.git
   cd urban-move
   git switch develop
   ```
3. Check that everything works before changing anything. No AWS account is needed:
   ```bash
   node .claude/skills/functions-registry/scripts/functions.mjs check
   terraform fmt -check -recursive applications
   terraform -chdir=applications/infra-core/envs/dev init -backend=false
   terraform -chdir=applications/infra-core/envs/dev validate
   ```

Files that Git ignores do not arrive with the clone: `terraform.tfvars`, `backend.hcl`, `.env`, AWS credentials and the
local state of `bootstrap`. They are only needed to deploy. Create them again from the `.example` files.

## Rules

| Found in the code | What to do |
|---|---|
| A comment that repeats the code | Delete it. |
| A comment that explains a value | Give the value a name with a `local`. |
| A comment that explains a reason | Check that the reason is in an ADR or a README, add it there if not, then delete it. |
| A `TODO` or a task number (`TF-06`) | Delete it. Pending work belongs in `MEMORY.md` or Trello. |
| A person's name in an example | Use a neutral one: `urbanmove-<owner>-dev-api`. |
| `description` in a variable or output | Keep it. It is Terraform's standard documentation, not a comment. Remove only names and task numbers. |

Example, in `modules/outbox_pipe/main.tf`:

```hcl
# Before
message_retention_seconds = 1209600 # 14 days: the stream keeps only 24 h

# After
message_retention_seconds = local.dlq_retention_days * local.seconds_per_day
```

**Do not rename a `resource` or a `module`.** Terraform identifies what it created by that name, so a rename means
"delete it and create it again", and a deleted table loses its data. Renaming a `local` or moving a block to another
file of the same folder is safe.

## How to work

Branch `refactor/terraform-readability`, from `develop`. One file per commit:

1. Read the file and understand each block before touching it.
2. Apply the rules above.
3. Run `fmt` and `validate` (above). If it is a module, run its tests too:
   ```bash
   terraform -chdir=applications/infra-core/modules/<module> init -backend=false
   terraform -chdir=applications/infra-core/modules/<module> test
   ```
4. Review `git diff`: only comments, `local` names and moved blocks may appear.

At the end, if the environment is deployed on AWS Emulator, `terraform plan` must answer **"No changes"**. Then open a
pull request to `develop`.

## Tasks

### 1. Split `envs/dev/main.tf`

Terraform reads all the `.tf` files of a folder as one, so this only changes where things are found. Done: these files
were moved to `stack/`, and `envs/dev` only calls it. Later, the tables and the consumers left `stack/`: each component has them
in its `infra/` ([ADR-0008](adr/0008-give-each-component-its-own-terraform.md)).

- [x] `providers.tf`: the `aws` provider.
- [x] `locals.tf`: name prefix, SSM prefix, tags and execution role.
- [x] `api.tf`: module `api`.
- [x] `events.tf`: module `bus` and the alarms topic.
- [x] `tables.tf`: `service_tables`, modules `table` and `outbox`.
- [x] `consumers.tf`: `functions`, `sqs_consumers`, `dynamodb_actions` and module `consumer`.

### 2. Remove the comments (28 lines in `envs/dev/main.tf`, about 95 in total)

- [x] `envs/dev`: the files above. Rename the local `functions` to `implemented_functions`, which replaces its comment.
- [x] `envs/dev/secrets.tf`, `envs/dev/versions.tf`
- [x] `modules/outbox_pipe`: its reasons are in ADR-0006.
- [x] `modules/event_consumer`: name the `* 6` of the visibility timeout, and the 4 and 14 days.
- [x] `modules/http_api`: its reasons are in ADR-0005.
- [x] `modules/event_bus`, `modules/mart_builder`, `modules/scheduled_lambda`
- [x] `modules/lambda_function`, `modules/http_lambda`, `modules/dynamodb_table`
- [x] `bootstrap`: its reasons are in ADR-0001.

### 3. Clean the `description` fields

- [x] Replace the example name `sergio` with `<owner>` (7 variables).
- [x] Remove the task numbers (`TF-03` to `TF-06`).
- [x] Root README: Terraform version 1.10.

## After the clean-up: fixes that do change behaviour

One pull request each, never mixed with the clean-up.

- [ ] **Alarms reach nobody.** The alarms topic uses the key `alias/aws/sns`, which CloudWatch is not allowed to use. It
  needs our own KMS key (about $1 per month on AWS).
- [ ] **Events can be lost before the queue.** If EventBridge cannot deliver to a consumer's SQS queue, the event has no
  DLQ: add one to `aws_cloudwatch_event_target`.
- [x] **SnapStart has no effect.** Every Lambda is now published behind an alias, and the triggers call the alias.
- [x] **Some changes must publish two events**, and the `outbox` attribute held only one. Each event is now its own item
  (ADR-0006).
- [x] **Active relocation orders could not be listed** without a `Scan`: the table now has the index `by-status`.
- [x] **Long function names did not fit in AWS** (64 characters with the prefix). The limit is now 32, checked by the
  registry.
- [ ] **HTTP functions are not deployed.** `modules/registry_functions` wires the triggers `sqs`, `s3`, `schedule` and `invoke`. It ignores,
  without an error, an `implemented` function with any other one (71 of the 94 are HTTP) and the mart builders. Wire them,
  and make Terraform fail when it skips one. `infra-core` must also publish the id of the API. It blocks the first HTTP function.
- [ ] **A service without `infra/` is not deployed**, and nothing warns about it. The registry check can require the folder when
  a function is `implemented`.
- [ ] **Rejected events have no alarm.** `validate-events` writes a warning and a file in `rejected/`, but nobody is
  told. A metric filter on that warning with an alarm is enough, once the alarms reach somebody.
- [ ] **Outbox owners can also call PutEvents.** `reservations-compensate` and `maintenance-orders-detect` get
  `events:PutEvents`, which ADR-0006 rejects. Give it only to functions that do not write to a service table.
- [ ] **The outbox Pipe has never run on AWS**, only on the emulator. Check once that `detail` arrives as JSON.
- [x] **Modules were tested with another provider version.** They accepted `>= 5.80`, so `terraform test` could download
  6.x while `envs/dev` deploys 5.x. Every folder now asks for `~> 5.80`.
- [ ] **Move to version 6 of the AWS provider**, everywhere at once. Two things to solve: on AWS Emulator it cannot read the
  tags of a bucket (it calls `<account>.127.0.0.1`, which does not exist), and `hash_key` is deprecated in the indexes of
  the tables.

Also pending, and a team decision: ADR-0002 (where Reservations and Rides run) is still "Proposed".

## Gaps with the assignment

[`assignment.md`](assignment.md) wins over everything. Still missing:

| Section | Missing |
|---|---|
| 4.2 | C4 context, container and component views (two critical services); sequence diagrams for maintenance and relocation; the data ownership table. |
| 10 | Docker images, at least for critical services (ADR-0002); a simple way to run the system locally; Java checks in the pipeline. |
