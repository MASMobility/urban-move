package com.urbanmove.datalake.validate.domain.model;

import java.util.List;

public record RejectedCheckedEvent(
    String eventId, String correlationId, List<String> problems, String line)
    implements CheckedEvent {

  public String summary() {
    return "eventId=%s correlationId=%s problems=%s".formatted(eventId, correlationId, problems);
  }
}
