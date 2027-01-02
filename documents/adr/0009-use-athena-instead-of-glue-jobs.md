# ADR-0009: Events enter the data lake through Lambda, and Athena SQL (not AWS Glue jobs) turns them into Parquet

- **Status:** Accepted
- **Date:** 2026-12-13
- **Last changed:** 2026-12-30
- **Decided by:** Alejandra Rodríguez
- **Related:** [ADR-0003](0003-stateless-services-and-race-guards.md) (state and marts),
  [the marts](../../applications/backend/data-marts/README.md) (where each one is stored),
  [ADR-0006](0006-outbox-event-carried-in-the-item.md) (events arrive at least once),
  [data-model.md](../data-model.md) ("Data lake")

## Problem

The assignment asks for a data lake in three zones (§8.1), fed from the event bus, and for marts that can be
recalculated by time window (§7.2). Events arrive one by one, sometimes repeated, sometimes late, and nothing
guarantees that they respect their contract. The lake must keep all of them, and queries on it must be cheap and
never count an event twice.

Two questions follow: how an event gets from the bus to `trusted/`, and what turns `trusted/` into Parquet. "AWS Glue"
names two things: the **Glue Data Catalog** (which files form which table), needed in every alternative, and **Glue
jobs**, Spark servers that transform data. Only the second is in question here.

The answer depends on volume. These are our estimates, at 5 events per ride and 1 KB per event:

| Size of the business | Rides a day | Events a day | Data a day |
| --- | --- | --- | --- |
| Canary Islands, normal day | 10,000 | 50,000 | 0.05 GB |
| Canary Islands, very busy day (the size we design for) | 20,000 | 100,000 | 0.1 GB |
| Medium-sized company in Spain, very busy day | 100,000 | 500,000 | 0.5 GB |

The readings of the vehicles are events too, and `ingest` and `validate` treat them as the others. They are ten times more, so another Lambda curates them, once an hour ([ADR-0010](0010-use-sqs-instead-of-kinesis-for-telemetry.md)).

## Alternatives

### From the bus to `raw/`

#### A. SQS and a Lambda that writes one file per group of events
- **Pros:** the same queue, DLQ and alarm as every other consumer; we choose the folders and names of the files, so a
  retry can overwrite instead of repeating.
- **Cons:** code to write and test; an event waits up to one minute for its group.

#### B. The same Lambda, one file per event
- **Pros:** the simplest code; no waiting.
- **Cons:** 100,000 tiny files on a busy day. S3 charges per request, not only per GB, and Athena opens every file:
  several times the cost of A (see "Consequences").

#### C. EventBridge to Amazon Data Firehose, without code
- **Pros:** nothing to write or run; Firehose groups by itself, and at our volume it is as cheap as A.
- **Cons:** Firehose names the files, so we could neither make retries harmless nor count events from the names; folders
  by event type need dynamic partitioning, which is billed apart. The assignment (§4.3) describes this step as a Lambda.

### From `trusted/` to `curated/`

#### D. A scheduled Lambda that runs SQL in Athena
- **Pros:** nothing to size or keep running; Athena writes the Parquet, so the Lambda only sends SQL; the same engine
  serves the marts of orders; 5 USD per TB read.
- **Cons:** only what SQL can express; a query can add files but not replace them.

#### E. A Glue Spark job
- **Pros:** handles terabytes; Python or Scala for logic that does not fit in SQL.
- **Cons:** every run bills at least 2 DPUs for one minute (about 0.015 USD) even for a few MB; adds Spark and a second
  language to a Java project.

#### F. A Lambda that writes Parquet in Java, once per file of `trusted/`
- **Pros:** data reaches `curated/` within seconds.
- **Cons:** heavy Parquet libraries; one tiny Parquet file per input file; it sees one file at a time, so it cannot
  remove duplicates.

#### G. Do nothing: query the JSON of `trusted/` directly
- **Pros:** no step to write or run.
- **Cons:** every query reads all the JSON and must remove duplicates itself.

## Decision

We use **A** and **D**. At our volume Athena does the same work as Glue for less money and with less code.

```text
bus -> SQS -> ingest -> raw/ -> SQS -> validate -> trusted/ -> curate (every 5 min) -> curated/
                                          |
                                          +-> rejected/
```

### 1. Ingest: from the bus to `raw/`

| Decision | Why |
| --- | --- |
| A group is up to 1,000 events or 60 seconds, whichever comes first. | One minute of delay does not matter for history, and it turns 100,000 files into about 13,000. Live screens do not use the lake: they read the state of their service. |
| At most two copies run at once. | With more, each copy would take fewer events and write smaller files. Two is the minimum AWS allows. |
| `raw/` keeps the event as it arrived; ingest does not judge it. | If a validation rule turns out to be wrong, the original is still there to process again. |
| `raw/` is split by the day the event **arrived** and by type. | The arrival time is set by EventBridge, so it can be trusted before validating. |
| There is no folder per producer, which §8.1 suggests. | Each type is published by a single service, so the type already says who. The producer is a column from `trusted/` on. |
| The file name is computed from its content. | Queues can deliver the same group twice: the second time overwrites the file instead of adding another. |
| The file name also says how many events it holds. | New events are counted by listing files, without opening them and without a counter to keep somewhere. |
| A message that cannot be read fails alone and ends in the DLQ, with an alarm. | One bad message must not block the other 999. |

### 2. Validate: from `raw/` to `trusted/`

| Decision | Why |
| --- | --- |
| S3 notifies a queue, not the Lambda directly. | Retries, a DLQ and an alarm, as in the rest of the system; a burst of files waits in the queue. |
| Bus events live in `raw/events/`. | The notification is limited to that folder, so the files that `validate-events` writes never start it again. |
| Events are checked against `documents/contracts/events.schema.json`, packaged in the jar. | One contract, not a copy of its rules in Java. Changing it and deploying again is enough. |
| An invalid event goes to `rejected/` with the list of what is wrong, and a warning in the log. | It is neither lost nor mixed with good data. Retrying would not fix it, so it does not go to the DLQ. |
| An event dated more than 5 minutes after it reached the bus is rejected too. | The contract cannot compare two dates, and no automatic rebuild would ever look at that day. Comparing with its arrival, not with the current time, gives the same answer when a file is validated again. |
| `trusted/` has the same columns for every type; the content stays as JSON text in `data`. | One table instead of 25, and a new event type needs no new table. |
| `trusted/` is split by the day the event **happened**, in UTC. | It is the day marts ask about: a ride at 23:59 that arrives at 00:01 counts for its own day. UTC has no days of 23 or 25 hours. |
| Athena works out the folders of `trusted/` by itself (partition projection). | No step to register each new day, and nothing to forget. |

### 3. Curate: from `trusted/` to `curated/`

| Decision | Why |
| --- | --- |
| It wakes up every 5 minutes and rebuilds a day only if there are **500 new events**, or **any new event and 15 minutes** since the last rebuild. | In busy hours data is fresh; in quiet hours we do not pay a rebuild per event; with nothing new it only lists files. Both numbers are Terraform variables. |
| What the last rebuild read is stored in the catalog, next to the day it describes. | The Lambda keeps nothing (ADR-0003) and no table is added. |
| Each run looks at the last 7 days, today included. | It closes the day after midnight and picks up events that arrive late, for example after sending again what failed. A day without new events is only listed, not rebuilt. |
| Older days are rebuilt on request, up to 31 days at a time. | This is the recalculation by time window of §7.2. |
| Each rebuild writes to a **new folder**, and then the catalog points to it. | Deleting and writing again, the usual way, leaves a moment when readers see half a day, and no day at all if the query fails. Here they see the old version or the new one. |
| Replaced folders are deleted one hour after they are replaced. | A query that had started on them can finish. |
| Duplicates are removed in the SQL, one row per `eventId`. | Only this step sees the whole day. Every earlier step may repeat an event safely. |
| One `curated_events` table, with a folder per domain inside each rebuild. | It follows the example of §8.1 and still has one query and one swap per day. See "The folders of `curated/`" below. |
| When a day changes, it starts the building of the marts. | Marts are built after the data is ready, not at a fixed hour that may be too early. |
| Runs may overlap. | Each one has its own folder, so there is no need to reserve concurrency, which is scarce in Academy accounts. |

#### The folders of `curated/`

```text
curated/events/day=2026-12-13/run=20261213T100000.000Z/domain=rides/
               which day      which version            which topic
```

- **`run` keeps old and new data apart.** Each rebuild has its own folder, named after the moment it started. The catalog has
  one entry per day and it points to one `run`. Changing that entry is a single step, so all the domains of a day change
  together or none does.
- **`domain` is what the event is about**, not who sent it: `IncidentReported` comes from the Incidents service and its
  domain is `maintenance`. In `raw/` and `trusted/` the event type already says the sender.
- **`domain` is a folder, not a partition of the catalog.** Queries filter by the column `event_domain`, which has the same
  value and is inside the files: Athena takes the folder's column out of them, so the two need different names. Each
  file has one domain, so Athena can skip most of the data of the others.

| Option | Why not |
| --- | --- |
| Only the column, without folders (what we had first) | Works the same at our size, but does not follow §8.1 and the bucket does not show what is inside. |
| `domain` as a partition of the catalog, or one table per domain | Eight changes per day instead of one. If the fourth fails, readers mix new rides with old reservations until a later rebuild works. |

The cost is more and smaller files per rebuild, up to eight times as many. This layout has only been checked with unit tests: that
Athena reads the folders inside `run` must be confirmed with `LakePipelineIT` and on AWS.

### 4. The bucket

- Encrypted with S3's own key, no public access, HTTPS only. Events carry no personal data (ADR-0004), so they do not
  need a KMS key of our own; `curated/profiles` will.
- Versioning is on: a file deleted or overwritten by mistake can be recovered for 7 days. Events never expire.
- Each function can only touch the folders it needs. For example, ingest can write in `raw/events/` and read nothing.
- A query that reads more than 1 GB is stopped, so a wrong query fails instead of costing money.

**When we would move to Glue jobs:**
- **Volume:** one run reads more than about 3 GB. That is what Athena reads for the price of the smallest Glue run, and
  30 times the busiest day we design for.
- **Complexity:** the transformation no longer fits in SQL, for example rebuilding routes from GPS points, preparing
  data to train a demand model, or combining many external sources.

## Consequences

- **Good:** a low cost, even deployed all month. Estimates of S3 requests plus Athena or Glue; the rest is cents:

  | | Normal days | All days very busy |
  | --- | --- | --- |
  | **This design** | **about 13 USD/month** | **about 18 USD/month** |
  | One file per event (B) | about 47 USD/month | about 122 USD/month |
  | Glue jobs instead of Athena (E), same frequency | about 46 USD/month | about 67 USD/month |

  The table counts two days checked per run. Checking seven adds about 3 USD/month of S3 listings on very busy days.
  Most of it is S3 requests, not Athena. We deploy on demand (ADR-0001), so the project pays cents.
- **Good:** every step can be repeated without harm, and any day can be rebuilt.
- **Good:** moving to Glue jobs changes only the last step. The files, the catalog and the marts stay the same.
- **Bad:** `curated/` is behind: about 7 minutes in busy hours and up to about 20 in quiet ones. That is enough for
  expected demand; the number of free vehicles comes live from Availability.
- **Bad:** an event that arrives a week late or more stays in `trusted/` until someone rebuilds that day by hand. A DLQ
  keeps messages for 14 days, so send them again within the first week.
- **Bad:** if the same event is published twice with different times around midnight, it can appear in two days.
- **Bad:** if starting the marts fails after its retries, they wait for the next change in the data.
- **Bad:** rejected events have a log line and a file, but no alarm yet.
- **Risks and how they are watched:** the whole path was tested on AWS Emulator with the real queues, bucket, catalog
  and Athena, but the emulator does not run Java Lambdas, so the test runs their code outside it. It has **not** run on
  AWS or in AWS Academy yet. In Academy every function uses `LabRole`, so the limits per folder do not apply there.
  Reaching the 1 GB limit of a query is the early warning to review this decision.

Prices: [Athena](https://aws.amazon.com/athena/pricing/), [Glue](https://aws.amazon.com/glue/pricing/) and
[S3](https://aws.amazon.com/s3/pricing/), list prices in us-east-1, consulted on 2026-12-13.

## Where it shows in the code

- `applications/backend/data-lake/architecture/`: one independent Lambda per step, each with its own jar (`ingest-events`, `validate-events`,
  `curate-events`), and `shared` for what they have in common. They are not a microservice: they have no API and nobody
  asks them for data, they run when there is something to process. The SQL is in
  `curate-events/src/main/resources/curate-events.sql`.
- `applications/backend/functions.json`: `ingest-events`, `validate-events` and `curate-events`, with their
  triggers, group sizes and permissions per folder.
- `applications/backend/data-lake/infra/modules/data_lake`: bucket, catalog tables and Athena workgroup.
  `applications/infra-core/modules/object_consumer`: the queue that S3 notifies.
- `applications/backend/data-lake/infra/lake.tf` connects them. `settings` in `main.tf`, in the same folder, holds the 500
  events and 15 minutes.
- `LakePipelineIT` (in `applications/backend/data-lake/integration-tests/`): the test of the whole path. `applications/backend/README.md` says how to
  run it.
