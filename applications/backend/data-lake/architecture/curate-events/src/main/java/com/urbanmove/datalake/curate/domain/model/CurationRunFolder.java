package com.urbanmove.datalake.curate.domain.model;

import com.urbanmove.datalake.shared.domain.model.LakeZone;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;

public final class CurationRunFolder {

  private static final DateTimeFormatter RUN =
      DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss.SSS'Z'").withZone(ZoneOffset.UTC);
  private static final Pattern RUN_IN_PATH = Pattern.compile("/run=([^/]+)/");

  private CurationRunFolder() {}

  public static String of(LocalDate day, CurationRun run) {
    return "%srun=%s/".formatted(LakeZone.CURATED.dayPrefix(day), RUN.format(run.startedAt()));
  }

  public static Instant startOf(String path) {
    return RUN_IN_PATH.matcher(path).results()
        .map(run -> RUN.parse(run.group(1), Instant::from))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Not a file of a rebuild: " + path));
  }
}
