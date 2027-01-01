# services

One folder, one Maven module and one jar per microservice (`reservations/`, `rides/`...). A microservice is a group of
Lambdas, one per handler, that share the same code. Only `identity` is written: the design of the 15 services is in
[functions.json](../functions.json), and their routes and events are in the tables of the [backend README](../README.md).

Each service follows the hexagonal packages of that README, with its handlers in `adapters/in` (`identity` groups them by topic there):

```text
services/<service>/
├── architecture/        # pom.xml and src/: the hexagonal code
├── infra/               # its Terraform: its table, if it owns one, and its Lambdas, read from functions.json
└── integration-tests/   # its Lambdas together, against real resources
```

`infra/` has its own state, so a service is deployed alone
([ADR-0008](../../../documents/adr/0008-give-each-component-its-own-terraform.md)). `reservations`, `maintenance-orders` and
`relocation-orders` already have it, because their tables exist before their code, and `identity` has its Lambdas. How to deploy them, and how to add another one, is in
the [infra-core README](../../infra-core/README.md).
