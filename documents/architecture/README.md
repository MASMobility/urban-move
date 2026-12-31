# Architecture diagrams

The diagrams of UrbanMove are written as text in [workspace.dsl](workspace.dsl), with
[Structurizr](https://docs.structurizr.com/dsl) and the C4 model. The file has two parts:

- `model`: what exists (Lambdas, tables, buckets) and how it is connected. Each thing is written once.
- `views`: the diagrams. Each one chooses what it shows of the model, so a change in the model reaches all of them.

| View | What it shows |
| --- | --- |
| `Deployment` | What each Terraform folder creates in the AWS account of one person ([ADR-0008](../adr/0008-give-each-component-its-own-terraform.md)). How to deploy it: [infra-core](../../applications/infra-core/README.md). |
| `DataLake` | The path of an event from the bus to `curated/`. The reason for each step: [ADR-0009](../adr/0009-use-athena-instead-of-glue-jobs.md). |
| `Telemetry` | The path of a reading, from the vehicle to `curated/`. The reason for each step: [ADR-0010](../adr/0010-use-sqs-instead-of-kinesis-for-telemetry.md). |
| `DataMarts` | How the marts are built from `curated/`, and the technology of each one. The reason for each: [README of the marts](../../applications/backend/data-marts/README.md). |

**A solid line is in the code; a dashed one is planned.** Solid does not mean that it is running: each person deploys
when they need it (ADR-0001).

## See the diagrams

With Docker, from the root of the repository (in Git Bash on Windows, put `MSYS_NO_PATHCONV=1` before the command):

```sh
docker run -it --rm -p 8080:8080 -v "$PWD/documents/architecture:/usr/local/structurizr" structurizr/structurizr local
```

Without Docker, with Java 21 or later: download
[structurizr.war](https://download.structurizr.com/structurizr.war) (about 220 MB) into this folder, where git ignores it, and run:

```sh
java -jar documents/architecture/structurizr.war local documents/architecture
```

Then open <http://localhost:8080>. After saving a change in `workspace.dsl`, reload the page. The viewer can also save each diagram
as an image, for the PDF. It writes `workspace.json` and `.structurizr/`, which git ignores.

## Change a diagram

1. Edit `workspace.dsl`. When something planned gets its code, remove its `Planned` tag, and the one of its arrows.
2. Check it: `java -jar documents/architecture/structurizr.war validate -workspace documents/architecture/workspace.dsl`.
3. Look at every view. `validate` finds mistakes in the text, not in the drawing: an arrow that starts or ends in a
   `deploymentNode` is valid, but the automatic layout then piles up all the boxes.

A box gets its AWS icon from its tag (`Lambda`, `S3`...). The icons are in `icons/` because the online themes of Structurizr no
longer exist. They come from [structurizr/themes](https://github.com/structurizr/themes) (`amazon-web-services-2023.01.31`)
and belong to AWS.

## Pending

- The views that the assignment asks for (§4.2): context, containers, components of two critical services, and the
  sequences of a reservation, the start of a ride, a maintenance withdrawal and a relocation.
- The EventBridge Scheduler of reservations, when its task is done.
- Which services read each mart. The list is already in `functions.json`; the views of §4.2 will draw it.
