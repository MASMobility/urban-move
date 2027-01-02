package com.urbanmove.datamarts.maintenance.ports.out;

import com.urbanmove.datamarts.maintenance.domain.model.MaintenanceOrder;
import java.util.List;

public interface MaintenanceOrderReader {

  List<MaintenanceOrder> everyOrder();
}
