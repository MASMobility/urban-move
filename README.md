# UrbanMove

Distributed urban mobility system (bicycles and scooters), **100% serverless on AWS**. Final project of Cloud
Computing (ULPGC).

The architecture is **stateless serverless microservices, stateless by default**: 15 services on Lambda behind one
HTTP API, Cognito for users, an EventBridge bus, and an S3 data lake that holds the complete history and feeds
the data marts. Only Reservations, Maintenance orders and Relocation orders own a DynamoDB table.

The official assignment is in [documents/assignment.md](documents/assignment.md) and **wins over everything else**. The
design is in `documents/adr/` and `documents/contracts/`; the rules for this repository are in `AGENTS.md`.

```
applications/     Everything that builds the system.
├── frontend/     Astro + Tailwind client apps: clients/, maintenance/ and dashboard/.
├── backend/      Java Lambdas grouped by purpose (services/, data-lake/, data-marts/, shared/) and the registry functions.json.
│                 Each service and the data lake have their own Terraform in infra/.
└── infra-core/   Terraform of what everybody shares (bus, API, alarms) and the modules that every infra/ uses.
devops/           Automation scripts for workflows: testing/, deployment/ and monitoring/.
documents/        The assignment (documents/assignment.md), architecture decision records (documents/adr/), the data model (documents/data-model.md), diagrams (documents/architecture/), vehicle states (documents/vehicle-states.md) and contracts (documents/contracts/).
```

Every folder has its own README so it can be shown on its own.

## Prerequisites

The whole team must have the same versions. Check with the commands in the last column.

| Tool | Version | What for | Install (Windows / macOS / Linux) | Check |
|---|---|---|---|---|
| Git | >= 2.40 | version control | `winget install Git.Git` / `brew install git` / `apt install git` | `git --version` |
| JDK | 21 (Temurin) | Java Lambdas | `winget install EclipseAdoptium.Temurin.21.JDK` / `brew install --cask temurin@21` / `apt install openjdk-21-jdk` | `java -version` |
| Maven | *do not install* | use the wrapper `./mvnw` (`mvnw.cmd` on Windows) committed in `applications/backend/` | n/a | `./mvnw -v` |
| Terraform | >= 1.10 | infrastructure as code | `winget install Hashicorp.Terraform` / `brew install terraform` / see releases.hashicorp.com | `terraform -version` |
| AWS CLI | v2 | credentials and manual tests | `winget install Amazon.AWSCLI` / `brew install awscli` | `aws --version` |
| Node.js | >= 22.20 | frontend (Astro) and skills CLI | `winget install OpenJS.NodeJS.LTS` / `brew install node` | `node -v` |
| Python | >= 3.10 | diagram skill, Locust load tests | `winget install Python.Python.3.12` / `brew install python` | `python --version` |
| Claude Code | latest | AI agents (team uses Claude Pro) | see [code.claude.com](https://code.claude.com/docs) | `claude --version` |

Python: `python -m pip install -r requirements.txt` (on Windows `python` instead of `python3`).

## Credentials

Never in the repo: environment variables only. Use
`aws configure sso`, environment variables or `~/.aws/credentials` (in AWS Academy they are copied from *AWS
Details* and expire with the session). `*.tfvars`, `*.tfstate` and `.env` are in `.gitignore`.

## AI agents (Claude Code)

- `AGENTS.md`: project instructions (`CLAUDE.md` imports it, so Claude Code loads it in every session).
- `.claude/skills/`: versioned skills, read natively by Claude Code (no symlinks, so it works the same on Windows).
- Every third-party skill includes `LICENSE` and `PROVENANCE.md` (origin, commit and local changes). Always
  review its `SKILL.md` and scripts before adding a new one.
- SDD agents (coordinator, planner, implementer, reviewer) to work from a written spec (`documents/specs/NNN-name/`,
  skill `sdd`). Each agent is one file in `.claude/agents/`. Launch the coordinator with `claude --agent coordinator`,
  or make it your default with `{ "agent": "coordinator" }` in `.claude/settings.local.json` (git-ignored).

`MEMORY.md` is the shared memory (at most 200 lines, lines are only appended at the end; `.gitattributes` makes
the additions of two people merge without conflict on `git merge` or `git pull`. GitHub's *Merge* button does
not use that rule: if a conflict shows up, resolve it by hand keeping both lines).

Harness checks (CI runs them too, in `.github/workflows/harness.yml`):

```bash
node .claude/skills/functions-registry/scripts/functions.mjs check # functions.json valid and README up to date
node --test ".claude/skills/functions-registry/scripts/*.test.mjs"  # tests of the validator
```

## Pipeline

GitHub Actions runs these checks on every push and pull request. Nothing is deployed from there.

| Workflow | What it checks |
|---|---|
| `harness.yml` | The function registry and its tool. |
| `backend.yml` | The Java code compiles without warnings, its unit tests pass and the jars are built. Publishes the JaCoCo coverage report. |
| `terraform.yml` | Format, `validate` of every folder that is deployed (`infra-core` and each `infra/`), and the tests of the modules, of `stack` and of the data lake. |

## Architecture decisions

See [documents/adr/](documents/adr/README.md), and the diagrams in [documents/architecture/](documents/architecture/README.md). Open questions and deferred work are in `MEMORY.md`.
