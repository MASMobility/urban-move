package com.urbanmove.datamarts.shared.ports.out;

import com.urbanmove.datamarts.shared.domain.model.MartTable;
import java.time.Instant;

public interface MartTableCatalog {

  void publish(MartTable table, Instant run);
}
