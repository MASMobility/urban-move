package com.urbanmove.datamarts.shared.adapters.out;

import com.urbanmove.datamarts.shared.domain.model.MartTable;
import com.urbanmove.shared.adapters.JsonSerializer;
import com.urbanmove.shared.ports.out.ObjectWriter;
import java.time.Instant;
import java.util.List;

public record JsonRowWriter(ObjectWriter files) {

  private static final String FILE = "rows.json";

  public void write(MartTable table, Instant run, List<JsonRow> rows) {
    files.write(
        table.folderOf(run) + FILE,
        JsonSerializer.writeLines(rows.stream().map(JsonRow::columns).toList()));
  }
}
