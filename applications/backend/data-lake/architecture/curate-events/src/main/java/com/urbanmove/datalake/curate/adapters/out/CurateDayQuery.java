package com.urbanmove.datalake.curate.adapters.out;

import com.urbanmove.shared.adapters.ResourceReader;
import java.time.LocalDate;

public record CurateDayQuery(String database) {

  private static final String TEMPLATE = ResourceReader.read("/curate-day.sql");

  String sql(LocalDate day, String destination) {
    return TEMPLATE
        .replace("{{database}}", database)
        .replace("{{day}}", day.toString())
        .replace("{{destination}}", destination);
  }
}
