package com.urbanmove.identity.adapters.out;

import com.urbanmove.identity.domain.model.RegisteredUser;
import com.urbanmove.identity.ports.out.RegistrationAnnouncer;
import com.urbanmove.shared.adapters.JsonSerializer;
import java.util.Map;
import software.amazon.awssdk.services.eventbridge.EventBridgeClient;
import software.amazon.awssdk.services.eventbridge.model.PutEventsRequestEntry;
import software.amazon.awssdk.services.eventbridge.model.PutEventsResponse;

public record EventBridgeRegistrationAnnouncer(EventBridgeClient bridge, String busName)
    implements RegistrationAnnouncer {

  private static final String EVENT_TYPE = "UserRegistered";

  @Override
  public void announce(RegisteredUser user) {
    PutEventsResponse response = bridge.putEvents(call -> call.entries(entryOf(user)));
    if (response.failedEntryCount() > 0) {
      throw new IllegalStateException("Not published: " + response.entries().get(0).errorCode());
    }
  }

  private PutEventsRequestEntry entryOf(RegisteredUser user) {
    return PutEventsRequestEntry.builder()
        .eventBusName(busName)
        .source("urbanmove.identity")
        .detailType(EVENT_TYPE)
        .detail(JsonSerializer.write(Map.of("metadata", metadataOf(user), "data", dataOf(user))))
        .build();
  }

  private static Map<String, Object> metadataOf(RegisteredUser user) {
    return Map.of(
        "eventId", user.eventId(),
        "eventType", EVENT_TYPE,
        "schemaVersion", 1,
        "occurredAt", user.registeredAt().toString(),
        "producer", "identity",
        "correlationId", user.eventId());
  }

  private static Map<String, String> dataOf(RegisteredUser user) {
    return Map.of("userId", user.userId(), "role", user.role().group());
  }
}
