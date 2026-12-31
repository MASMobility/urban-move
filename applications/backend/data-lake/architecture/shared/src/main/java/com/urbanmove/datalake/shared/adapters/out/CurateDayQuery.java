package com.urbanmove.datalake.shared.adapters.out;

import java.time.LocalDate;

public record CurateDayQuery(String template, String database) {

  public String sql(LocalDate day, String destination) {
    return template
        .replace("{{database}}", database)
        .replace("{{day}}", day.toString())
        .replace("{{destination}}", destination);
  }
}
