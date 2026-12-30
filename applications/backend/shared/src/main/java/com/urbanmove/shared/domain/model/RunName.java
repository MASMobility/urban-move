package com.urbanmove.shared.domain.model;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;

public final class RunName {

  private static final DateTimeFormatter RUN =
      DateTimeFormatter.ofPattern("'run='yyyyMMdd'T'HHmmss.SSS'Z'").withZone(ZoneOffset.UTC);
  private static final Pattern RUN_IN_PATH = Pattern.compile("/(run=[^/]+)/");

  private RunName() {}

  public static String of(Instant startedAt) {
    return RUN.format(startedAt);
  }

  public static Instant startOf(String path) {
    return RUN_IN_PATH.matcher(path).results()
        .map(run -> RUN.parse(run.group(1), Instant::from))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Not a file of a rebuild: " + path));
  }
}
