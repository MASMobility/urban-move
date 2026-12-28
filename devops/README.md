# devops

Automation scripts that the CI/CD workflows run, split by what they automate. The Terraform code is not here: it
describes the system, so it lives in [`applications/infra-core/`](../applications/infra-core/README.md) and in the
`infra/` folder of each component of the backend.

| Folder | Content |
|---|---|
| `testing/` | Scripts that run tests across layers (for example the Locust load tests of assignment §15). Empty for now. |
| `deployment/` | Scripts that deploy the system. Empty for now except for `documentation/`. |
| `deployment/documentation/` | Scripts that build documentation on deploy, such as compiling the `.tex` sources into PDF. Empty for now. |
| `monitoring/` | Scripts that check the deployed system (CloudWatch logs, metrics, alarms). Empty for now. |

Empty folders keep a `.gitkeep` so git tracks them; delete it when the first script arrives.
