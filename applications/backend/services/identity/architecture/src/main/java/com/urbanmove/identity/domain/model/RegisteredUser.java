package com.urbanmove.identity.domain.model;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

public record RegisteredUser(String userId, Role role, Instant registeredAt) {

  public String eventId() {
    String operation = "UserRegistered:" + userId;
    return UUID.nameUUIDFromBytes(operation.getBytes(StandardCharsets.UTF_8)).toString();
  }
}
