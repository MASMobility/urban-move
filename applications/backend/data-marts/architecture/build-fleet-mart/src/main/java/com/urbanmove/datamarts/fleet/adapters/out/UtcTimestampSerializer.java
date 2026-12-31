package com.urbanmove.datamarts.fleet.adapters.out;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

final class UtcTimestampSerializer {

  private UtcTimestampSerializer() {}

  static String write(Instant instant) {
    return LocalDateTime.ofInstant(instant, ZoneOffset.UTC).toString().replace('T', ' ');
  }
}
