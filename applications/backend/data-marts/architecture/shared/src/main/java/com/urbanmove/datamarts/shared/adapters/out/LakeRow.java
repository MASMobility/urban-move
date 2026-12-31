package com.urbanmove.datamarts.shared.adapters.out;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;

public record LakeRow(Map<String, String> values) {

  public String text(String column) {
    return optionalText(column)
        .orElseThrow(() -> new IllegalStateException("The lake returned no " + column));
  }

  public Optional<String> optionalText(String column) {
    return Optional.ofNullable(values.get(column));
  }

  public long wholeNumber(String column) {
    return Long.parseLong(text(column));
  }

  public BigDecimal number(String column) {
    return new BigDecimal(text(column));
  }

  public Optional<BigDecimal> optionalNumber(String column) {
    return optionalText(column).map(BigDecimal::new);
  }

  public Instant instant(String column) {
    return toInstant(text(column));
  }

  public Optional<Instant> optionalInstant(String column) {
    return optionalText(column).map(LakeRow::toInstant);
  }

  private static Instant toInstant(String utc) {
    return LocalDateTime.parse(utc.replace(' ', 'T')).toInstant(ZoneOffset.UTC);
  }
}
