package com.urbanmove.datalake.ingest.adapters.in;

import static com.urbanmove.shared.SampleEvent.eventId;
import static com.urbanmove.shared.SampleEvent.rideFinished;
import static com.urbanmove.shared.SampleEvent.vehicleBatteryLow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.urbanmove.datalake.ingest.application.RawEventArchive;
import com.urbanmove.datalake.shared.domain.model.EventFile;
import com.urbanmove.shared.InMemoryObjectStore;
import com.urbanmove.shared.RecordingActivityLog;
import com.urbanmove.shared.SampleSqsEvent;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class IngestEventsHandlerTest {

  private static final String RIDE_1 = rideFinished(eventId(1), "2026-12-13T10:00:00Z");
  private static final String RIDE_2 = rideFinished(eventId(2), "2026-12-13T10:00:01Z");
  private static final String BATTERY = vehicleBatteryLow(eventId(3));

  private final InMemoryObjectStore lake = new InMemoryObjectStore();
  private final RecordingActivityLog log = new RecordingActivityLog();
  private final IngestEventsHandler handler =
      new IngestEventsHandler(new RawEventArchive(lake, log), log);

  @Test
  void groupsTheBatchInOneFilePerType() {
    List<String> failed = ingest(RIDE_1, BATTERY, RIDE_2);

    assertEquals(List.of(), failed);
    assertEquals(2, lake.files.size());
    String rides = onlyKeyUnder("raw/events/day=2026-12-13/event_type=RideFinished/");
    assertEquals(2, EventFile.parse(rides).events());
    assertEquals(RIDE_1 + "\n" + RIDE_2, lake.read(rides));
  }

  @Test
  void aRetryOfTheSameBatchWritesTheSameFile() {
    ingest(RIDE_1, RIDE_2);
    Set<String> firstTry = Set.copyOf(lake.files.keySet());

    ingest(RIDE_2, RIDE_1);

    assertEquals(firstTry, lake.files.keySet());
  }

  @Test
  void aBrokenMessageFailsAloneAndTheRestIsStored() {
    List<String> failed = ingest(RIDE_1, "not json", "{\"detail-type\":\"RideFinished\"}", BATTERY);

    assertEquals(List.of("message-1", "message-2"), failed);
    assertEquals(2, log.errors.size());
    assertEquals(2, lake.files.size());
  }

  @Test
  void onlyTheMessagesOfTheFileThatFailedAreDeliveredAgain() {
    lake.failWhenWritingUnder = "raw/events/day=2026-12-13/event_type=RideFinished/";

    List<String> failed = ingest(RIDE_1, BATTERY, RIDE_2);

    assertEquals(List.of("message-0", "message-2"), failed);
    assertEquals(1, lake.files.size());
  }

  @Test
  void anEventWithLineBreaksTakesOneLine() {
    ingest(RIDE_1.replace("\"resources\"", "\r\n  \"resources\""));

    assertEquals(1, lake.files.firstEntry().getValue().lines().count());
  }

  @Test
  void lineSeparatorsInsideATextAreContentAndAreKept() {
    String note = "first\u2028second\u0085third";

    ingest(RIDE_1.replace("ride-1", note));

    assertTrue(lake.files.firstEntry().getValue().contains(note));
  }

  @Test
  void anEventThatBreaksItsContractIsStillStoredAsItArrived() {
    String withoutContent = "{\"detail-type\":\"RideFinished\",\"time\":\"2026-12-13T10:00:05Z\"}";

    assertTrue(ingest(withoutContent).isEmpty());
    assertEquals(withoutContent, lake.files.firstEntry().getValue());
  }

  private List<String> ingest(String... bodies) {
    return SampleSqsEvent.failedIds(handler.handleRequest(SampleSqsEvent.of(bodies), null));
  }

  private String onlyKeyUnder(String prefix) {
    List<String> keys = lake.list(prefix);
    assertEquals(1, keys.size(), keys::toString);
    return keys.getFirst();
  }
}
