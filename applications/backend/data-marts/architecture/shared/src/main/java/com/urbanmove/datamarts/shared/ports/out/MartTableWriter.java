package com.urbanmove.datamarts.shared.ports.out;

import com.urbanmove.datamarts.shared.domain.model.MartTable;
import java.time.Instant;

public interface MartTableWriter {

  void write(MartTable table, Instant run);
}
