package com.urbanmove.shared.adapters.out;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.urbanmove.shared.FakeEventBridgeClient;
import com.urbanmove.shared.adapters.JsonDeserializer;
import com.urbanmove.shared.domain.model.DomainEvent;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.eventbridge.model.PutEventsRequestEntry;

class EventBridgeEventPublisherTest {

  private static final DomainEvent RIDE =
      new DomainEvent(
          "event-1",
          "RideStarted",
          Instant.parse("2026-12-31T10:00:00Z"),
          "flow-1",
          Optional.of("event-0"),
          Map.of("rideId", "ride-1"));

  private final FakeEventBridgeClient bus = new FakeEventBridgeClient();
  private final EventBridgeEventPublisher publisher =
      new EventBridgeEventPublisher(bus, "bus", new EventProducer("Rides", "urbanmove.rides"));

  @Test
  void anEventSaysWhatHappenedAndWhoSaysIt() {
    publisher.publish(List.of(RIDE));

    PutEventsRequestEntry sent = bus.sent().getFirst();
    assertEquals("urbanmove.rides/RideStarted", sent.source() + "/" + sent.detailType());
    assertEquals(
        JsonDeserializer.read(
            """
            {"metadata":{"eventId":"event-1","eventType":"RideStarted","schemaVersion":1,
            "occurredAt":"2026-12-31T10:00:00Z","producer":"Rides","correlationId":"flow-1",
            "causationId":"event-0"},"data":{"rideId":"ride-1"}}"""),
        JsonDeserializer.read(sent.detail()));
  }

  @Test
  void theBusReceivesTenEventsAtATime() {
    publisher.publish(Collections.nCopies(21, RIDE));

    assertEquals(List.of(10, 10, 1), bus.eventsPerCall());
  }

  @Test
  void anEventThatTheBusRefusesIsAnError() {
    bus.refuse(1);

    assertThrows(IllegalStateException.class, () -> publisher.publish(List.of(RIDE)));
  }
}
