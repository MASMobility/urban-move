# ADR-0010: Telemetry goes through SQS and the Telemetry service to the bus, without Kinesis or Firehose

- **Status:** Accepted
- **Date:** 2026-12-31
- **Decided by:** Alejandra Rodríguez
- **Related:** [ADR-0003](0003-stateless-services-and-race-guards.md) (why the Telemetry service has no table),
  [ADR-0005](0005-one-http-api-with-device-authorizer.md) (route and device key),
  [ADR-0009](0009-use-athena-instead-of-glue-jobs.md) (the path of every event in the lake)

## Problem

Vehicles send their battery, position and kilometres (assignment, §4.1). Each reading must reach the Telemetry service, which warns
of a low battery, and the data lake, which keeps and checks all of them. The assignment also asks how the busiest parts scale (§7.2),
and this is the busiest one.

We design for a small city of 1,000 vehicles, and check that the design holds if it grows. **Estimate**, with one hour of riding a day
per vehicle, a reading every 15 seconds while riding and every 15 minutes while parked, and one vehicle in ten riding at the peak:

| Vehicles | Readings a day | Per second, average | Per second, peak |
| --- | --- | --- | --- |
| 1,000 | 332,000 | 4 | 8 |
| 10,000 | 3.3 million | 38 | 77 |
| 100,000 | 33 million | 384 | 767 |

Two questions follow. What do the readings wait in until they are read? And do they follow the same path as the other events?

## Alternatives for carrying the readings

### A. SQS
- **Pros:** a standard queue takes a [nearly unlimited](https://docs.aws.amazon.com/AWSSimpleQueueService/latest/SQSDeveloperGuide/standard-queues.html)
  number of messages per second, with nothing to size. If readings arrive faster than they are read, they wait, and Lambda
  [runs more copies](https://docs.aws.amazon.com/lambda/latest/dg/services-sqs-scaling.html) by itself. A group that fails goes back to the
  queue and does not hold back the others. It is what the events already use: same DLQ, alarm and code.
- **Cons:** one reader per queue, no order, and a message cannot be read again once processed.

### B. Kinesis, with Firehose or our own Lambda
- **Pros:** several readers read the same data, in order per vehicle, and can read it again. Firehose needs no code to reach `raw/`.
- **Cons:** it grows by shards of [1,000 records or 1 MB per second](https://docs.aws.amazon.com/streams/latest/dev/service-sizes-and-limits.html),
  which we or AWS add. A shard is read in order, so a batch that fails holds back the ones behind it until it is skipped or set aside.
  Firehose names the files, so a retry can repeat readings and `curate` cannot count the new ones by their names (ADR-0009).

### What decides

**Load does not decide.** Even with 100,000 vehicles, the peak fits in one shard, and in SQS without sizing anything. What decides is how
many readers need every reading, in order:

| Kinesis would give | Do we need it? |
| --- | --- |
| Several independent readers | No. One service reads the readings, and publishes them as events. |
| Order per vehicle | No. Each reading carries its time. |
| Reading the same data again | Not here. `raw/` keeps every reading. |
| Reaction within a second | No. A warning some seconds late is as useful. |

## Alternatives for the path of a reading

### C. A path of its own to the lake, without the bus
- **Pros:** readings and events never share a queue or a file.
- **Cons:** another `ingest`, another `validate` and other folders that do for readings what already exists for events. Whoever wants to
  react to a reading later (the anomaly rules, a mart) finds no event.

### D. One more event, and only `curate` separate
- **Pros:** one path to understand and watch. `ingest-events` and `validate-events` work with any event type, so they need no new code: they
  already write one folder per type.
- **Cons:** readings and events share the queue of `ingest-events`, so a very big peak of readings could delay the events behind them.

`curate` cannot be shared. There are some ten readings per business event (estimate: 332,000 against 30,000 a day), and `curate-events`
rebuilds whole days every 5 minutes for the marts. No mart uses the readings, so nine of every ten rows it wrote would be for nobody.

## Decision

We use **A** and **D**. The rule: **the same path for everything, and separate only where the volume matters.**

```text
vehicle -> API Gateway -> SQS -> telemetry-report-readings -> event bus -> ingest-events -> validate-events -+-> curate-events (5 min) -> marts
                                 (TelemetryReported,                                                         +-> curate-telemetry (1 h)
                                  VehicleBatteryLow)
```

| Decision | Why |
| --- | --- |
| The Telemetry service receives the readings, like any other service. | It is its responsibility in the assignment (§4.1), and warnings do not wait for the lake. |
| A queue in front of it, which API Gateway fills by itself (`SQS-SendMessage`). | A peak waits instead of being rejected, and nothing is lost while the service fails. |
| It has no table. | One reading is enough to know that a battery is low. |
| Each reading is published as `TelemetryReported`. Its id comes from the vehicle and the time. | A vehicle that retries sends the same time, so the repeated reading is the same event and `curate-telemetry` keeps one. |
| `VehicleBatteryLow` is published when the battery is below 20 % (`LOW_BATTERY_PCT`). Its id comes from the vehicle and the hour. | A vehicle with a low battery sends many readings. Consumers discard the repeated warnings of an hour, as any repeated event. |
| A package with a reading that cannot be read ends in the DLQ, and its good readings are published. | One bad reading does not discard the rest, and the original is kept to look into it. |
| Packages wait for 24 hours at most, and a failed one goes to the DLQ for 14 days, with an alarm. | If nobody reads the queue for a day, old readings are not worth keeping. |
| `curate-events` skips the readings, and `curate-telemetry` rebuilds only them, once an hour. | Each one has its own schedule and limits, and only the first one starts the marts. They share all the code: each adds its handler and its SQL. |

The rest works as in ADR-0009.

## How it scales

| Part | How it grows | What limits it |
| --- | --- | --- |
| Queues | By themselves | Nothing at these sizes |
| `telemetry-report-readings`, `ingest-events` and `validate-events` | More copies in parallel, each with a group of messages or a file. `maxConcurrency` in `functions.json` sets how many | The concurrent Lambdas of the account, shared with all the services |
| Event bus | By itself, up to the [quota of the region](https://docs.aws.amazon.com/eventbridge/latest/userguide/eb-quota.html), which can be raised | Nothing at these sizes: 767 events per second at most |
| `raw/` and `trusted/` | One folder per day and event type, so a query reads only what it asks for | Nothing at these sizes |
| `curate-telemetry` | One day at a time, and only days with new readings | It reads the whole day again: 1 GB per query, some 2.4 million readings a day or **7,000 vehicles** (estimate, 440 bytes per reading) |

**The two bottlenecks, and what to do about them (§7.2):**

1. **`curate-telemetry` reads the whole day again.** First, raise `max_gigabytes_per_query`. Next, split the folders by hour, so only the
   last hours are rebuilt. Last, add only the new rows, with a table format made for it such as Apache Iceberg.
2. **The readings could take the Lambdas that reservations and rides need.** The queue allows a limit: with `maxConcurrency`, a peak
   makes the readings wait, not the users. If they ever delay the other events in `ingest-events`, they get a queue of their own with the
   same Lambda code. Vehicles also send several readings per package, so there are fewer calls.

Kinesis would solve neither of them.

## Consequences

- **Good:** a reading is an event like the others. A new consumer only needs a rule on the bus.
- **Good:** the busiest data cannot slow down the marts, and a peak of readings cannot take the Lambdas of the users.
- **Good:** changing to Kinesis later touches only how readings arrive at the Telemetry service.
- **Bad:** a vehicle gets a 202 before its reading is checked. What is wrong is found out later, in the DLQ or in `rejected/`.
- **Bad:** readings are not in order. Whoever compares two of them must use their time.
- **Bad:** a package with one bad reading is tried again before it goes to the DLQ, so its good readings are published more than once.
  They are the same events, so `curate-telemetry` keeps one of each.

**When to review it:** when several services need every reading in order (a live map, fraud detection), Kinesis; near 7,000 vehicles,
the first bottleneck.

**What has been checked:** on AWS Emulator, that API Gateway leaves the body untouched in the queue, and the whole path from that queue
to `curated_telemetry` with `TelemetryPipelineIT`. The emulator answers 200 instead of 202, and writes the list `fault_codes` to
Parquet as text, so reading one code of it is still to be checked. Nothing has run on AWS, and there has been no load test.

**Pending:** the route is not created until `telemetry-authorize-device` exists, because nobody would guard it. `telemetry-apply-rules`
(anomalies) is still `planned`.

## Where it shows in the code

- `applications/backend/functions.json`: `telemetry-report-readings` and `curate-telemetry`, with their triggers and limits.
- `applications/backend/services/telemetry/`: the service, with its Terraform.
- `applications/backend/data-lake/architecture/shared`: how a day is rebuilt, for events and readings (`CuratedDataset`).
- `applications/infra-core/modules/queue_route`: the route that writes to a queue. `registry_functions` uses it.
- `applications/backend/data-lake/infra/modules/data_lake/telemetry.tf`: table `curated_telemetry`.
- `TelemetryPipelineIT` in `applications/backend/data-lake/integration-tests/`.
