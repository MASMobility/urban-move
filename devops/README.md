# devops

Automation of the project, split by what it automates. Each folder will hold the scripts for its area; the
Terraform code lives in `deployment/` because deploying is what it does.

| Folder | Content |
|---|---|
| `documentation/` | Scripts that build documentation, such as compiling the `.tex` sources into PDF. Empty for now. |
| `testing/` | Scripts that run tests across layers (for example the Locust load tests of assignment §15). Empty for now. |
| `deployment/` | [`infrastructure/`](deployment/infrastructure/README.md): Terraform for every environment. Deployment scripts go next to it. |
| `monitoring/` | Scripts that check the deployed system (CloudWatch logs, metrics, alarms). Empty for now. |

Empty folders keep a `.gitkeep` so git tracks them; delete it when the first script arrives.
