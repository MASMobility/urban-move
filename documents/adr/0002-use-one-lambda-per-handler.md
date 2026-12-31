# ADR-0002: One Lambda per handler, except the HTTP routes of Reservations and Rides, which run in containers on ECS Fargate

- **Status:** Proposed (until accepted, the decision in force is one Lambda per handler for everything, accepted 2026-10-24)
- **Date:** 2026-10-24
- **Last changed:** 2026-12-13
- **Decided by:** one Lambda per handler: UrbanMove team (communicated by Marcial). Containers for Reservations and
  Rides: proposed by Alejandra Rodríguez, for the team to decide.
- **Related:** [ADR-0003](0003-stateless-services-and-race-guards.md), [ADR-0005](0005-one-http-api-with-device-authorizer.md), `applications/backend/functions.json`

## Problem

We must decide where the code of each microservice runs. A **handler** is the Java class and method that runs
one entry point. It is not the same as an endpoint: many handlers are triggered by a queue, a schedule, a file in
S3 or API Gateway as an authorizer. The registry has 96 handlers: 71 with an HTTP route, 9 that consume a queue,
8 invoked by another function, 4 scheduled, 1 on S3, 1 Cognito trigger, 1 authorizer and 1 started by EventBridge Scheduler.

The assignment shapes the choice:

- §4.3: reservation expiry, maintenance detection, lake ingestion and mart building are Lambdas.
- §7.1 asks for at least four of eight fault-tolerance mechanisms; one of them is *"Health checks en
  microservicios y reinicio automático de contenedores"*.
- §7.2: *"la app de usuarios y los servicios de reservas y viajes deben poder escalar horizontalmente"*, and
  *"las Lambdas deben poder procesar eventos en paralelo"*. Lambda already scales horizontally (one copy per
  concurrent request).
- §10 lists in the minimum pipeline *"Construir imágenes Docker para los microservicios desplegables o, al menos,
  para los servicios críticos"*, but §14 (what is needed to pass) and the rubric accept *"construcción de
  artefactos o imágenes"*.
- §9 values *"Contenedores desplegados en ECS, App Runner, Kubernetes, Docker Compose o alternativa
  justificada"*, and §15 values *"Despliegue de contenedores en ECS y publicación de imágenes en ECR"*.

Java Lambdas also start slowly (cold start), once per new concurrent copy. SnapStart, the usual fix, is on for every
Lambda on AWS: Terraform publishes a version and every trigger calls it through the alias `live`.

## Alternatives

### A. One Lambda per handler for everything (the decision until now)
- **Pros:** least privilege per function; each function scales and fails on its own; nothing is paid while idle;
  one registry and one deployment pattern.
- **Cons:** no Docker image for any service: it passes §14 with artifacts, but §10 asks for images and §9 and §15
  value containers, so the choice must be justified.
  Java cold starts on user routes, which SnapStart shortens but does not remove; a flow through several functions can
  pay them several times.

### B. One Lambda per microservice, with an internal router
- **Pros:** far fewer Lambdas and cold starts.
- **Cons:** IAM is that of the whole service; a failure or a load spike affects all its routes; still no Docker
  images.

### C. Lambda container images (each function packaged as a Docker image in ECR)
- **Pros:** Docker images and ECR, with Lambda's scaling and pricing.
- **Cons:** still no health checks or restarts, and no credit for ECS. SnapStart works with images built on the AWS
  Java base image (checked in the AWS documentation on 2026-12-13).

### D. Every microservice in containers; Lambda only for §4.3 and event consumers
- **Pros:** the closest to the assignment's picture of microservices plus Lambdas; no cold starts on any route.
- **Cons:** 15 services paid by the hour, most of them idle (estimate: about 270 USD/month with one 0.5 vCPU,
  1 GB task each, us-east-1 list price); 15 images, health checks and scaling policies to maintain.

### E. Containers only for the HTTP routes of Reservations and Rides; one Lambda per handler for the rest
- **Pros:** meets §10 as written and earns §9 and §15, with the two services §7.2 names; no cold starts on the
  critical user flows (reserve, start and finish a ride); runs locally with `docker compose`; everything
  event-driven keeps Lambda's per-request cost and parallelism.
- **Cons:** two runtime patterns; a VPC and an hourly cost while deployed.

## Decision

Option E. The 7 HTTP routes of Reservations (`POST /reservations`, `GET /reservations/active`,
`POST /reservations/{reservationId}/confirm`, `POST /reservations/{reservationId}/cancel`) and Rides
(`POST /rides`, `GET /rides/active`, `POST /rides/{rideId}/finish`) run as one ECS Fargate service per
microservice. Each is built as a Docker image, pushed to ECR, checked by a health check, and scaled horizontally
on load. API Gateway keeps validating the Cognito token before a request reaches them. Every other handler stays
one Lambda per handler, including Reservations' expiry (§4.3), its event consumers and the handler Rides invokes
to start a ride. Each microservice keeps one Maven module: the container serves its HTTP handlers, and Lambda
runs the rest.

Zones and Availability stay on Lambda. Zones answers the same rarely-changing data to everyone, so a cache in
front absorbs most of its traffic. Availability is the most called user read; it moves to a container only if the
load tests show its cold starts hurt.

## Consequences

- **Good:** §10 is met as written, and §9 and §15 are earned; Reservations and Rides scale with tasks that stay warm; no cold start
  on the critical flows; a task killed on purpose is restarted by ECS, which gives a failure scenario for the
  report.
- **Bad:** each task is paid every hour while deployed (estimate: about 18 USD/month for 0.5 vCPU and 1 GB,
  us-east-1 list price; 2 services with 1-2 tasks each), so the stack is destroyed after use. Containers need a
  VPC, subnets and security groups; public subnets with a public IP avoid a NAT gateway (about 32 USD/month).
- **Bad:** least privilege is per service in a container, not per handler; `functions.json`, its registry tool
  and the Terraform must learn a second kind of function.
- **Risks and how they are watched:** the AWS Emulator documentation does not list ECS, so it is checked before
  any module is written; if it is missing, containers run locally with `docker compose` and on ECS only in AWS.
  Whether AWS Academy runs Fargate tasks with `LabRole` is checked too. If ADR-0005 moves to a REST API, a load
  balancer is needed in front of the containers (an HTTP API reaches them through Cloud Map without one).
  Cold starts on the remaining user routes are measured in the load tests.

## Where it shows in the code

- `applications/backend/functions.json`: one entry per handler; the 7 container routes will be marked as such.
- `applications/backend/services/reservations/architecture/`, `applications/backend/services/rides/architecture/`: one Maven module each, plus a `Dockerfile` (to be written).
- `applications/infra-core/`: an ECS service, ECR repository and VPC module (to be written), next to `lambda_function`.
