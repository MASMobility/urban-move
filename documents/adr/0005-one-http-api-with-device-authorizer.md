# ADR-0005: One HTTP API (API Gateway v2) for every service, device keys checked by a Lambda authorizer, and an AppSync GraphQL API for the dashboard

- **Status:** Accepted; the AppSync part is Proposed until the team agrees
- **Date:** 2026-12-09
- **Last changed:** 2026-12-31
- **Related:** [ADR-0003](0003-stateless-services-and-race-guards.md), [ADR-0004](0004-cognito-for-authentication.md)

Every route sits behind a single API Gateway **HTTP API** (v2). User, staff and admin routes use its built-in Cognito JWT authorizer. The per-device key on `POST /telemetry/readings` is checked by a small Lambda REQUEST authorizer with a cached result, because HTTP APIs have no API keys or usage plans. The dashboard also gets a GraphQL API (AWS AppSync), which tells it that something changed without being asked and answers several queries in one request.

## Context and problem

The API edge needs three things: Cognito JWTs validated before any Lambda runs (ADR-0004), throttling, and a per-device API key used only on `POST /telemetry/readings`. API Gateway offers two flavours that can do this:

- **REST API (v1):** API keys and usage plans built in, Cognito user pool authorizer, per-method throttling, request validation, caching, WAF and service integrations for any AWS action.
- **HTTP API (v2):** cheaper and simpler, built-in JWT authorizer, stage and per-route throttling, Lambda and first-class AWS integrations (Kinesis `PutRecord` among them), but **no API keys or usage plans**.

The per-device key is the only requirement HTTP API does not cover natively. The choice also depends on the local test environment (ADR-0001: the same Terraform on a local emulator and on AWS). LocalStack's free Hobby plan does not include HTTP API, but the team runs AWS Emulator, which does.

The dashboard has a fourth need: it joins several aggregates on one screen and should change when the fleet does. An HTTP API only answers when it is asked. The assignment (§3) asks for real aggregated data, not for a live view, so this is an improvement and nothing else may depend on it.

## Decision drivers

- Every edge requirement is met: JWT before any Lambda, throttling, a key per device on telemetry.
- The same Terraform runs locally and on AWS Academy, with the edge testable on a laptop.
- Little Terraform to write and maintain for about 40 routes registered in `applications/backend/functions.json`.
- Low cost per request, since load tests (Locust) send millions of requests.
- As few APIs to run as possible: a second one needs a reason that the first cannot meet.
- No new table (ADR-0003) to know who is connected.

## Considered options

1. **One REST API.** Device keys and quotas are native, and a usage plan per key adds a per-device rate limit. Costs 3.5 times more per request, needs one Terraform resource per path segment plus method and integration per route, and needs a manual redeploy trigger on every change.
2. **An HTTP API for users and a REST API only for telemetry.** Native device keys where they are needed, cheap API elsewhere, but two APIs, two domains and two sets of logs and throttling to run.
3. **One HTTP API, device key checked by a Lambda REQUEST authorizer.** Chosen.

For the dashboard:

1. **The dashboard asks the HTTP API every few seconds.** Nothing new to run, but it is never live, and most answers bring no change.
2. **An API Gateway WebSocket API.** Live, but it needs a table with the open connections (a change to ADR-0003), Lambdas to connect, disconnect and send, and an authorizer of our own, because it has none for Cognito.
3. **AWS AppSync (GraphQL) with subscriptions.** AppSync keeps the connections, checks the Cognito tokens and groups, and EventBridge can call it without a Lambda. Chosen.

## Decision outcome

Chosen options: 3 and, for the dashboard, 3.

- **API:** one HTTP API with a `$default` stage and auto-deploy. Each route is one Lambda (`AWS_PROXY`, payload 2.0, 29 s timeout) except `POST /telemetry/readings`.
- **Users, staff and admins:** the JWT authorizer validates the Cognito token (issuer, audience, signature, expiry) before any Lambda runs. Groups are checked in the service, per `x-roles`.
- **Devices:** a Lambda REQUEST authorizer reads the `x-api-key` header (the name in `documents/contracts/api.json`) and allows or denies with a simple response. Its result is cached per key for 300 s, so a device sending a reading every few seconds invokes it about once every five minutes. A revoked key therefore stops working within 5 minutes.
- **Throttling:** a stage-wide rate and burst limit, and a per-route override for telemetry. A 429 never reaches a Lambda.
- **Telemetry ingestion:** `POST /telemetry/readings` keeps its direct-to-Kinesis design through the HTTP API's first-class `Kinesis-PutRecord` integration: one batch is one record (at most 1 MB).
- **Dashboard:** `documents/contracts/dashboard.graphql` is its contract. A rule on the bus sends each event about a vehicle to the mutation `publishVehicleActivity`, which only AWS can call, and AppSync passes it to every open `onVehicleActivity`. The message has the event id, its type, its time and the `vehicleId`, never the `userId`.
- **Its queries:** `kpis`, `fleetHealth` and `zoneBalance` call the routes of Operational analytics on the HTTP API with the token of the same person. AppSync holds no logic and reads no mart, so the rules stay in one place. A subscription says *that* something changed; the query says *what* the total is now.
- **Its failures:** an event that cannot be delivered in 60 s is dropped and raises an alarm. An old one is worthless on a live screen, and the lake has it. Without AppSync, the dashboard still works by asking the HTTP API.

Cost per million requests (us-east-1): HTTP API 1.00 USD; REST API 3.50 USD. The device authorizer adds about 1 USD per million invocations without cache (inside Lambda's free tier at this scale), and the cache cuts invocations about 30-fold.

Both flavours were checked end to end on AWS Emulator 1.0.1168 (2026-12-09): routes invoking Lambda, the JWT authorizer with a real Cognito token, the device authorizer (200 / 403 / 401) and throttling (429). REST API keys and usage plans also worked, so the emulator does not decide between them.

## Consequences

- Good: cheaper per request and lower latency than a REST API.
- Good: shorter Terraform. One module creates the API, its stage and both authorizers, and each route is one `http_lambda` module fed from `functions.json`.
- Good: one API for the services, with one log group and one throttling configuration.
- Good: the dashboard adds no Lambda and no table.
- Bad: the device key is our code: a Lambda authorizer to write, test and register in `functions.json`, and a store of hashed device keys to choose (an SSM parameter per device, or a change to ADR-0003 if a table is needed).
- Bad: no per-device quota as REST usage plans give. Only per-route limits exist, so one noisy device shares the telemetry route's limit with the others.
- Bad: a revoked key keeps working until its cache entry expires (up to 300 s).
- Bad: a second API and a second contract to maintain. The types of `dashboard.graphql` repeat those of `api.json`.
- Bad: the queries of the dashboard cross two APIs, so they are a little slower than calling the HTTP API.
- Bad: AppSync has not been checked on AWS Emulator, so it is deployed only with `target = "aws"`.
- Neutral: LocalStack Hobby cannot run this edge; the team tests on AWS Emulator or on AWS.
- Neutral: moving to a REST API later only touches the edge (the API module and the route module). The handlers do not change, because both flavours can send them the same proxy event.

## Confirmation

- Terraform has one `aws_apigatewayv2_api`, one `aws_appsync_graphql_api` and no `aws_api_gateway_rest_api`.
- A request without a token, or with an invalid one, gets 401 from API Gateway, with no service Lambda invoked (ADR-0004).
- `POST /telemetry/readings` returns 401 without `x-api-key`, 403 with an unknown key, and 2xx with a valid one.
- A burst above the route's limit gets 429.
- The `Kinesis-PutRecord` integration is checked on AWS Emulator before the Telemetry service is built (not tested yet).
- The first deployment on AWS checks what mocks cannot: that EventBridge accepts the ARN of the GraphQL endpoint (built from the id in its URL), that `LabRole` may call AppSync in Academy, and that an event on the bus reaches an open subscription.
- A person of the group `users` gets `Unauthorized` from every query and subscription of the dashboard.
