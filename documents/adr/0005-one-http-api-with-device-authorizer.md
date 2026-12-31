# ADR-0005: One HTTP API (API Gateway v2) instead of a REST API; device keys checked by a Lambda authorizer

- **Status:** Accepted
- **Date:** 2026-12-09
- **Last changed:** 2026-12-31 (telemetry goes to SQS, ADR-0010)
- **Related:** [ADR-0003](0003-stateless-services-and-race-guards.md), [ADR-0004](0004-cognito-for-authentication.md)

Every route sits behind a single API Gateway **HTTP API** (v2). User, staff and admin routes use its built-in Cognito JWT authorizer. The per-device key on `POST /telemetry/readings` is checked by a small Lambda REQUEST authorizer with a cached result, because HTTP APIs have no API keys or usage plans.

## Context and problem

The API edge needs three things: Cognito JWTs validated before any Lambda runs (ADR-0004), throttling, and a per-device API key used only on `POST /telemetry/readings`. API Gateway offers two flavours that can do this:

- **REST API (v1):** API keys and usage plans built in, Cognito user pool authorizer, per-method throttling, request validation, caching, WAF and service integrations for any AWS action.
- **HTTP API (v2):** cheaper and simpler, built-in JWT authorizer, stage and per-route throttling, Lambda and first-class AWS integrations (SQS `SendMessage` among them), but **no API keys or usage plans**.

The per-device key is the only requirement HTTP API does not cover natively. The choice also depends on the local test environment (ADR-0001: the same Terraform on a local emulator and on AWS). LocalStack's free Hobby plan does not include HTTP API, but the team runs AWS Emulator, which does.

## Decision drivers

- Every edge requirement is met: JWT before any Lambda, throttling, a key per device on telemetry.
- The same Terraform runs locally and on AWS Academy, with the edge testable on a laptop.
- Little Terraform to write and maintain for about 40 routes registered in `applications/backend/functions.json`.
- Low cost per request, since load tests (Locust) send millions of requests.
- One API to run, not two.

## Considered options

1. **One REST API.** Device keys and quotas are native, and a usage plan per key adds a per-device rate limit. Costs 3.5 times more per request, needs one Terraform resource per path segment plus method and integration per route, and needs a manual redeploy trigger on every change.
2. **An HTTP API for users and a REST API only for telemetry.** Native device keys where they are needed, cheap API elsewhere, but two APIs, two domains and two sets of logs and throttling to run.
3. **One HTTP API, device key checked by a Lambda REQUEST authorizer.** Chosen.

## Decision outcome

Chosen option: 3.

- **API:** one HTTP API with a `$default` stage and auto-deploy. Each route is one Lambda (`AWS_PROXY`, payload 2.0, 29 s timeout) except `POST /telemetry/readings`.
- **Users, staff and admins:** the JWT authorizer validates the Cognito token (issuer, audience, signature, expiry) before any Lambda runs. Groups are checked in the service, per `x-roles`.
- **Devices:** a Lambda REQUEST authorizer reads the `x-api-key` header (the name in `documents/contracts/api.json`) and allows or denies with a simple response. Its result is cached per key for 300 s, so a device sending a reading every few seconds invokes it about once every five minutes. A revoked key therefore stops working within 5 minutes.
- **Throttling:** a stage-wide rate and burst limit, and a per-route override for telemetry. A 429 never reaches a Lambda.
- **Telemetry ingestion:** `POST /telemetry/readings` writes to the SQS queue in front of the Telemetry service, through the HTTP API's first-class `SQS-SendMessage` integration: one batch is one message (at most 1 MB). A peak waits in the queue instead of starting one Lambda per request. How it scales, and why it is not Kinesis, is in [ADR-0010](0010-use-sqs-instead-of-kinesis-for-telemetry.md).

Cost per million requests (us-east-1): HTTP API 1.00 USD; REST API 3.50 USD. The device authorizer adds about 1 USD per million invocations without cache (inside Lambda's free tier at this scale), and the cache cuts invocations about 30-fold.

Both flavours were checked end to end on AWS Emulator 1.0.1168 (2026-12-09): routes invoking Lambda, the JWT authorizer with a real Cognito token, the device authorizer (200 / 403 / 401) and throttling (429). REST API keys and usage plans also worked, so the emulator does not decide between them.

## Consequences

- Good: cheaper per request and lower latency than a REST API.
- Good: shorter Terraform. One module creates the API, its stage and both authorizers, and each route is one `http_lambda` module fed from `functions.json`.
- Good: one API, one log group and one throttling configuration.
- Bad: the device key is our code: a Lambda authorizer to write, test and register in `functions.json`, and a store of hashed device keys to choose (an SSM parameter per device, or a change to ADR-0003 if a table is needed).
- Bad: no per-device quota as REST usage plans give. Only per-route limits exist, so one noisy device shares the telemetry route's limit with the others.
- Bad: a revoked key keeps working until its cache entry expires (up to 300 s).
- Neutral: LocalStack Hobby cannot run this edge; the team tests on AWS Emulator or on AWS.
- Neutral: moving to a REST API later only touches the edge (the API module and the route module). The handlers do not change, because both flavours can send them the same proxy event.

## Confirmation

- Terraform has one `aws_apigatewayv2_api` and no `aws_api_gateway_rest_api`.
- A request without a token, or with an invalid one, gets 401 from API Gateway, with no service Lambda invoked (ADR-0004).
- `POST /telemetry/readings` returns 401 without `x-api-key`, 403 with an unknown key, and 2xx with a valid one.
- A burst above the route's limit gets 429.
- The `SQS-SendMessage` integration leaves the body untouched in the queue (checked on AWS Emulator on 2026-12-31, without the authorizer).
