package com.urbanmove.datamarts.maintenance.ports.out;

import com.urbanmove.datamarts.maintenance.domain.model.MaintenanceOrder;
import com.urbanmove.datamarts.shared.domain.model.MartTable;
import java.time.Instant;
import java.util.List;

public interface MaintenanceOrderWriter {

  void write(MartTable table, Instant run, List<MaintenanceOrder> orders);
}
