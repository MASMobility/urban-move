package com.urbanmove.datalake.shared.domain.model;

import java.time.LocalDate;
import java.util.Locale;

public enum LakeZone {
  RAW,
  TRUSTED,
  REJECTED,
  CURATED;

  static LakeZone named(String name) {
    return valueOf(name.toUpperCase(Locale.ROOT));
  }

  public String dayPrefix(LocalDate day) {
    return "%s/events/day=%s/".formatted(name().toLowerCase(Locale.ROOT), day);
  }
}
