# Provenance

Vendored unmodified from the AWS Agent Toolkit skill catalog, as recommended by https://github.com/aws/aws-emulator (README, "With an AI coding agent").
- skill: `aws-emulator`, skillVersion v2, downloaded 2026-12-08
- command: `aws agent-toolkit get-skill-file --skill-name aws-emulator --file-path <file> --region us-east-1` for each file listed by `get-skill-metadata` (the upstream `add-skill` installs globally, not per project)
- license: see LICENSE (copied from aws/aws-emulator; CC0-1.0)
Note: the skill covers AWS Emulator only, not LocalStack (ADR-0001 currently picks LocalStack).
