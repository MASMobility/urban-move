package com.urbanmove.identity.domain.model;

import com.urbanmove.shared.domain.model.NameBasedId;
import java.time.Instant;

public record RegisteredUser(String userId, Role role, Instant registeredAt) {

  public String eventId() {
    return NameBasedId.of("UserRegistered:" + userId);
  }
}
