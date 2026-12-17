package com.urbanmove.datalake.curate.adapters.in;

import com.urbanmove.datalake.curate.domain.model.DayWindow;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

record DayWindowRequest(Map<String, Object> event) {

  Optional<DayWindow> window() {
    return event.containsKey("from") || event.containsKey("to")
        ? Optional.of(new DayWindow(day("from"), day("to")))
        : Optional.empty();
  }

  private LocalDate day(String field) {
    return text(field).map(LocalDate::parse).orElseThrow(() -> missing(field));
  }

  private Optional<String> text(String field) {
    return Optional.ofNullable(event.get(field))
        .filter(String.class::isInstance)
        .map(String.class::cast);
  }

  private static IllegalArgumentException missing(String field) {
    return new IllegalArgumentException("The window needs '%s' as YYYY-MM-DD".formatted(field));
  }
}
