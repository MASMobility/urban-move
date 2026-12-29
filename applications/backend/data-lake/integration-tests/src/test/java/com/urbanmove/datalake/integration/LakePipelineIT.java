package com.urbanmove.datalake.integration;

import static com.urbanmove.shared.SampleEvent.rideFinished;
import static com.urbanmove.shared.SampleEvent.vehicleBatteryLow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.amazonaws.services.lambda.runtime.events.SQSEvent.SQSMessage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.urbanmove.datalake.curate.adapters.in.CurateEventsHandler;
import com.urbanmove.datalake.ingest.adapters.in.IngestEventsHandler;
import com.urbanmove.datalake.validate.adapters.in.ValidateEventsHandler;
import com.urbanmove.shared.SampleSqsEvent;
import com.urbanmove.shared.configuration.AwsClientFactory;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import software.amazon.awssdk.services.athena.AthenaClient;
import software.amazon.awssdk.services.athena.model.Datum;
import software.amazon.awssdk.services.athena.model.QueryExecutionState;
import software.amazon.awssdk.services.eventbridge.EventBridgeClient;
import software.amazon.awssdk.services.eventbridge.model.PutEventsRequestEntry;
import software.amazon.awssdk.services.eventbridge.model.PutEventsResponse;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.Message;

@EnabledIfEnvironmentVariable(named = "AWS_ENDPOINT_URL", matches = "https://127\\.0\\.0\\.1:\\d+")
@EnabledIfEnvironmentVariable(named = "LAKE_PREFIX", matches = ".+")
class LakePipelineIT {

  private static final String PREFIX = System.getenv("LAKE_PREFIX");
  private static final String BUCKET = System.getenv("BUCKET_DATALAKE");
  private static final ObjectMapper JSON = new ObjectMapper();

  private static final EventBridgeClient BUS = AwsClientFactory.create(EventBridgeClient.builder());
  private static final SqsClient QUEUES = AwsClientFactory.create(SqsClient.builder());
  private static final S3Client S3 = AwsClientFactory.create(S3Client.builder());
  private static final AthenaClient ATHENA = AwsClientFactory.create(AthenaClient.builder());

  @BeforeAll
  static void theEmulatorMustNotTakeTheMessages() {
    LambdaClient lambda = AwsClientFactory.create(LambdaClient.builder());
    lambda.listEventSourceMappings(request -> {}).eventSourceMappings().stream()
        .filter(mapping -> mapping.functionArn().contains(PREFIX))
        .forEach(
            mapping ->
                lambda.updateEventSourceMapping(
                    request -> request.uuid(mapping.uuid()).enabled(false)));
  }

  @Test
  void everyValidEventReachesTheCuratedTableExactlyOnce() throws Exception {
    Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    String today = LocalDate.ofInstant(now, ZoneOffset.UTC).toString();
    String ride = UUID.randomUUID().toString();
    String battery = UUID.randomUUID().toString();
    String broken = UUID.randomUUID().toString();

    publish(
        rideFinished(ride, now.toString()),
        rideFinished(ride, now.toString()),
        vehicleBatteryLow(battery).replace("2026-12-13T10:00:00Z", now.toString()),
        rideFinished(broken, now.toString()).replace("\"userId\":\"user-1\",", ""));
    consume(PREFIX + "-ingest-events", new IngestEventsHandler());
    consume(PREFIX + "-validate-events", new ValidateEventsHandler());

    assertEquals(4, eventsIn("raw/events/", ride, battery, broken));
    assertEquals(3, eventsIn("trusted/events/day=" + today, ride, battery, broken));
    assertEquals(1, eventsIn("rejected/events/", ride, battery, broken));

    CurateEventsHandler curate = new CurateEventsHandler();
    assertTrue(curate.handleRequest(Map.of(), null).contains(today));

    assertEquals(
        List.of(
            List.of("RideFinished", "rides", "zone-a", "zone-b", "20.0", "3.5", now.toString()),
            List.of("VehicleBatteryLow", "fleet", "", "", "", "", now.toString())),
        query(
            """
            SELECT event_type, event_domain, from_zone_id, to_zone_id, duration_min, cost_amount,
              date_format(occurred_at, '%%Y-%%m-%%dT%%H:%%i:%%sZ')
            FROM curated_events
            WHERE day = '%s' AND event_id IN ('%s', '%s', '%s')
            ORDER BY event_type"""
                .formatted(today, ride, battery, broken)));

    assertEquals(
        List.of(), curate.handleRequest(Map.of(), null), "nothing is new, so nothing is rebuilt");
    assertEquals(
        List.of(today), curate.handleRequest(Map.of("from", today, "to", today), null));
    assertEquals(
        List.of(List.of("1")),
        query("SELECT count(*) FROM curated_events WHERE event_id = '%s'".formatted(ride)));
  }

  private static void publish(String... events) {
    List<PutEventsRequestEntry> entries =
        Stream.of(events).map(LakePipelineIT::parse).map(LakePipelineIT::toEntry).toList();
    PutEventsResponse response = BUS.putEvents(request -> request.entries(entries));
    assertEquals(0, response.failedEntryCount());
  }

  private static PutEventsRequestEntry toEntry(JsonNode event) {
    return PutEventsRequestEntry.builder()
        .eventBusName(PREFIX + "-bus")
        .source(event.path("source").asText())
        .detailType(event.path("detail-type").asText())
        .detail(event.path("detail").toString())
        .build();
  }

  private static JsonNode parse(String json) {
    try {
      return JSON.readTree(json);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static void consume(String queue, RequestHandler<SQSEvent, SQSBatchResponse> handler) {
    String url = QUEUES.getQueueUrl(request -> request.queueName(queue)).queueUrl();
    List<Message> messages = receive(url);
    assertTrue(!messages.isEmpty(), () -> "no messages arrived at " + queue);
    while (!messages.isEmpty()) {
      SQSEvent batch = SampleSqsEvent.of(messages.stream().map(LakePipelineIT::toLambda).toList());
      assertEquals(List.of(), handler.handleRequest(batch, null).getBatchItemFailures());
      messages.forEach(
          message ->
              QUEUES.deleteMessage(
                  request -> request.queueUrl(url).receiptHandle(message.receiptHandle())));
      messages = receive(url);
    }
  }

  private static List<Message> receive(String url) {
    return QUEUES
        .receiveMessage(
            request -> request.queueUrl(url).maxNumberOfMessages(10).waitTimeSeconds(5))
        .messages();
  }

  private static SQSMessage toLambda(Message message) {
    return SampleSqsEvent.message(message.messageId(), message.body());
  }

  private static long eventsIn(String prefix, String... eventIds) {
    return S3
        .listObjectsV2Paginator(request -> request.bucket(BUCKET).prefix(prefix))
        .contents()
        .stream()
        .map(S3Object::key)
        .flatMap(
            key ->
                S3.getObjectAsBytes(request -> request.bucket(BUCKET).key(key))
                    .asUtf8String()
                    .lines())
        .filter(line -> Stream.of(eventIds).anyMatch(line::contains))
        .count();
  }

  private static List<List<String>> query(String sql) throws InterruptedException {
    String id =
        ATHENA
            .startQueryExecution(
                request ->
                    request
                        .workGroup(System.getenv("ATHENA_WORKGROUP"))
                        .queryExecutionContext(
                            context -> context.database(System.getenv("LAKE_DATABASE")))
                        .queryString(sql))
            .queryExecutionId();
    QueryExecutionState state = QueryExecutionState.QUEUED;
    while (state == QueryExecutionState.QUEUED || state == QueryExecutionState.RUNNING) {
      Thread.sleep(500);
      state =
          ATHENA
              .getQueryExecution(request -> request.queryExecutionId(id))
              .queryExecution()
              .status()
              .state();
    }
    assertEquals(QueryExecutionState.SUCCEEDED, state);
    return ATHENA.getQueryResults(request -> request.queryExecutionId(id)).resultSet().rows()
        .stream()
        .skip(1)
        .map(row -> row.data().stream().map(LakePipelineIT::text).toList())
        .toList();
  }

  private static String text(Datum value) {
    return value.varCharValue() == null ? "" : value.varCharValue();
  }
}
