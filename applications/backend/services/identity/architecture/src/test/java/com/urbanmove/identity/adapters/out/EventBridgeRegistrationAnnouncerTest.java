package com.urbanmove.identity.adapters.out;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import com.urbanmove.identity.domain.model.RegisteredUser;
import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.shared.adapters.JsonDeserializer;
import com.urbanmove.shared.adapters.ResourceReader;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.eventbridge.EventBridgeClient;
import software.amazon.awssdk.services.eventbridge.model.PutEventsRequest;
import software.amazon.awssdk.services.eventbridge.model.PutEventsRequestEntry;
import software.amazon.awssdk.services.eventbridge.model.PutEventsResponse;
import software.amazon.awssdk.services.eventbridge.model.PutEventsResultEntry;

class EventBridgeRegistrationAnnouncerTest {

  private static final RegisteredUser USER =
      new RegisteredUser("user-1", Role.USERS, Instant.parse("2026-12-31T10:00:00Z"));

  private final List<PutEventsRequestEntry> published = new ArrayList<>();

  @Test
  void theEventFollowsItsContract() {
    new EventBridgeRegistrationAnnouncer(bridgeWithFailures(0), "bus").announce(USER);

    assertEquals("bus", published.get(0).eventBusName());
    assertEquals(List.of(), problemsOf(envelopeOf(published.get(0))));
  }

  @Test
  void anEventThatIsNotPublishedIsAFailure() {
    EventBridgeRegistrationAnnouncer announcer =
        new EventBridgeRegistrationAnnouncer(bridgeWithFailures(1), "bus");

    assertThrows(IllegalStateException.class, () -> announcer.announce(USER));
  }

  private static JsonNode envelopeOf(PutEventsRequestEntry entry) {
    ObjectNode envelope =
        (ObjectNode)
            JsonDeserializer.read(
                "{\"version\":\"0\",\"id\":\"bus-1\",\"time\":\"2026-12-31T10:00:01Z\"}");
    envelope.put("detail-type", entry.detailType()).put("source", entry.source());
    return envelope.set("detail", JsonDeserializer.read(entry.detail()));
  }

  private static List<String> problemsOf(JsonNode event) {
    JsonNode contract = JsonDeserializer.read(ResourceReader.read("/contracts/events.schema.json"));
    String id = contract.path("$id").asText();
    return SchemaRegistry.withDefaultDialect(
            SpecificationVersion.DRAFT_2020_12,
            registry -> registry.schemas(Map.of(id, contract.toString())))
        .getSchema(SchemaLocation.of(id + "#/$defs/UserRegistered"))
        .validate(event)
        .stream()
        .map(Object::toString)
        .toList();
  }

  private EventBridgeClient bridgeWithFailures(int failures) {
    return new EventBridgeClient() {
      @Override
      public PutEventsResponse putEvents(PutEventsRequest request) {
        published.addAll(request.entries());
        return PutEventsResponse.builder()
            .failedEntryCount(failures)
            .entries(
                List.of(PutEventsResultEntry.builder().errorCode("InternalFailure").build()))
            .build();
      }

      @Override
      public String serviceName() {
        return "events";
      }

      @Override
      public void close() {}
    };
  }
}
