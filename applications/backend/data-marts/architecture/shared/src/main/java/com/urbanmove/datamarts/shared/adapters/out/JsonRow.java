package com.urbanmove.datamarts.shared.adapters.out;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public final class JsonRow {

  private static final DateTimeFormatter TIMESTAMP =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS").withZone(ZoneOffset.UTC);

  private final Map<String, Object> columns = new LinkedHashMap<>();

  public JsonRow text(String name, String value) {
    columns.put(name, value);
    return this;
  }

  public JsonRow optionalText(String name, Optional<String> value) {
    value.ifPresent(present -> text(name, present));
    return this;
  }

  public JsonRow number(String name, long value) {
    columns.put(name, value);
    return this;
  }

  public JsonRow optionalNumber(String name, Optional<Long> value) {
    value.ifPresent(present -> number(name, present));
    return this;
  }

  public JsonRow optionalTimestamp(String name, Optional<Instant> value) {
    return optionalText(name, value.map(TIMESTAMP::format));
  }

  public Map<String, Object> columns() {
    return Collections.unmodifiableMap(columns);
  }
}
