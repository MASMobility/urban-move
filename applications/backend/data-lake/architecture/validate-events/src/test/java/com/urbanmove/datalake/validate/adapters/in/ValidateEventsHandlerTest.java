package com.urbanmove.datalake.validate.adapters.in;

import static com.urbanmove.shared.SampleEvent.eventId;
import static com.urbanmove.shared.SampleEvent.rideFinished;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.urbanmove.datalake.validate.adapters.out.JsonLinesCheckedEventWriter;
import com.urbanmove.datalake.validate.adapters.out.SchemaEventChecker;
import com.urbanmove.datalake.validate.application.RawFileValidator;
import com.urbanmove.datalake.validate.domain.rules.OccurrenceLimit;
import com.urbanmove.shared.InMemoryObjectStore;
import com.urbanmove.shared.RecordingActivityLog;
import com.urbanmove.shared.SampleSqsEvent;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ValidateEventsHandlerTest {

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final SchemaEventChecker CONTRACT = SchemaEventChecker.load();
  private static final OccurrenceLimit LIMIT = new OccurrenceLimit(Duration.ofMinutes(5));
  private static final String RAW_DAY = "raw/events/day=2026-12-13/event_type=RideFinished/";
  private static final String VALID = rideFinished(eventId(1), "2026-12-13T10:00:00Z");
  private static final String INVALID = VALID.replace("\"rideId\":\"ride-1\",", "");

  private final InMemoryObjectStore lake = new InMemoryObjectStore();
  private final RecordingActivityLog log = new RecordingActivityLog();
  private final ValidateEventsHandler handler =
      new ValidateEventsHandler(
          new RawFileValidator(
              lake, CONTRACT, LIMIT, new JsonLinesCheckedEventWriter(lake), log),
          log);

  @Test
  void aValidEventIsTrustedWithOneColumnPerField() throws Exception {
    lake.write(RAW_DAY + "1-ab.json", VALID);

    assertEquals(List.of(), validate(notificationOf(RAW_DAY + "1-ab.json")));

    JsonNode event =
        JSON.readTree(
            lake.read("trusted/events/day=2026-12-13/event_type=RideFinished/1-ab.json"));
    assertEquals(eventId(1), event.path("event_id").asText());
    assertEquals("2026-12-13T10:00:00Z", event.path("occurred_at").asText());
    assertTrue(event.path("causation_id").isNull());
    assertTrue(event.path("data").isTextual(), "data must be text, so any event fits the table");
    assertEquals("ride-1", JSON.readTree(event.path("data").asText()).path("rideId").asText());
  }

  @Test
  void anInvalidEventIsSetAsideWithTheReasonAndTheRestGoesOn() throws Exception {
    lake.write(RAW_DAY + "2-ab.json", VALID + "\n" + INVALID);

    assertEquals(List.of(), validate(notificationOf(RAW_DAY + "2-ab.json")));

    assertEquals(1, lake.list("trusted/events/day=2026-12-13/event_type=RideFinished/1-ab").size());
    JsonNode rejected =
        JSON.readTree(
            lake.read("rejected/events/day=2026-12-13/event_type=RideFinished/1-ab.json"));
    assertTrue(rejected.path("problems").toString().contains("rideId"), rejected::toString);
    assertEquals(INVALID, rejected.path("event").asText());
    assertEquals(1, log.warnings.size());
    assertTrue(log.warnings.getFirst().contains("correlationId=flow-1"));
  }

  @Test
  void theTrustedDayIsWhenItHappenedInUtcNotWhenItArrived() {
    String beforeMidnight = rideFinished(eventId(2), "2026-12-13T00:30:00+01:00");
    lake.write(RAW_DAY + "2-ab.json", VALID + "\n" + beforeMidnight);

    validate(notificationOf(RAW_DAY + "2-ab.json"));

    assertEquals(1, lake.list("trusted/events/day=2026-12-12/").size());
    assertEquals(1, lake.list("trusted/events/day=2026-12-13/").size());
  }

  @Test
  void anEventFromTheFutureIsSetAside() {
    String future = rideFinished(eventId(2), "2035-01-01T00:00:00Z");
    lake.write(RAW_DAY + "2-ab.json", VALID + "\n" + future);

    validate(notificationOf(RAW_DAY + "2-ab.json"));

    assertEquals(1, lake.list("trusted/").size());
    assertEquals(1, lake.list("rejected/events/day=2026-12-13/").size());
    assertTrue(log.warnings.getFirst().contains("occurredAt is later"));
  }

  @Test
  void validatingTheSameFileTwiceWritesTheSameFiles() {
    lake.write(RAW_DAY + "2-ab.json", VALID + "\n" + INVALID);
    validate(notificationOf(RAW_DAY + "2-ab.json"));
    Map<String, String> firstTry = Map.copyOf(lake.files);

    validate(notificationOf(RAW_DAY + "2-ab.json"));

    assertEquals(firstTry, lake.files);
  }

  @Test
  void onlyTheMessageThatFailedIsDeliveredAgain() {
    lake.write(RAW_DAY + "1-ab.json", VALID);

    List<String> failed =
        validate(notificationOf(RAW_DAY + "1-cd.json"), notificationOf(RAW_DAY + "1-ab.json"));

    assertEquals(List.of("message-0"), failed);
    assertEquals(1, lake.list("trusted/").size());
  }

  @Test
  void theTestMessageOfS3IsIgnored() {
    assertEquals(
        List.of(), validate("{\"Service\":\"Amazon S3\",\"Event\":\"s3:TestEvent\"}"));
  }

  private static String notificationOf(String key) {
    String encoded = key.replace("=", "%3D");
    return "{\"Records\":[{\"s3\":{\"object\":{\"key\":\"%s\"}}}]}".formatted(encoded);
  }

  private List<String> validate(String... bodies) {
    return SampleSqsEvent.failedIds(handler.handleRequest(SampleSqsEvent.of(bodies), null));
  }
}
