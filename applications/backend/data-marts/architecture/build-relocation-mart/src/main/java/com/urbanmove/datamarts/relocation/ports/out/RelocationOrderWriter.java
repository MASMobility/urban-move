package com.urbanmove.datamarts.relocation.ports.out;

import com.urbanmove.datamarts.relocation.domain.model.RelocationOrder;
import com.urbanmove.datamarts.shared.domain.model.MartTable;
import java.time.Instant;
import java.util.List;

public interface RelocationOrderWriter {

  void write(MartTable table, Instant run, List<RelocationOrder> orders);
}
