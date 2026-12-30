package com.urbanmove.datamarts.shared.domain.model;

import com.urbanmove.shared.domain.model.RunName;
import java.time.Instant;

public record MartTable(String mart, String name) {

  public String folder() {
    return "%s/%s/".formatted(mart, name);
  }

  public String folderOf(Instant run) {
    return "%s%s/".formatted(folder(), RunName.of(run));
  }
}
