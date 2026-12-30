package com.urbanmove.datamarts.shared.adapters.in;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public record ChangedDaysRequest(Map<String, Object> event) {

  public List<LocalDate> days() {
    return names().stream().map(LocalDate::parse).sorted().distinct().toList();
  }

  private List<String> names() {
    return Optional.ofNullable(event.get("days"))
        .filter(List.class::isInstance)
        .map(days -> ((List<?>) days).stream().map(String::valueOf).toList())
        .filter(days -> !days.isEmpty())
        .orElseThrow(ChangedDaysRequest::missingDays);
  }

  private static IllegalArgumentException missingDays() {
    return new IllegalArgumentException("The request needs 'days', a list of YYYY-MM-DD");
  }
}
