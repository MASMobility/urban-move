package com.urbanmove.datamarts.fleet.adapters.out;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

final class UtcTimestampDeserializer {

  private UtcTimestampDeserializer() {}

  static Instant read(String timestamp) {
    return LocalDateTime.parse(timestamp.replace(' ', 'T')).toInstant(ZoneOffset.UTC);
  }
}
