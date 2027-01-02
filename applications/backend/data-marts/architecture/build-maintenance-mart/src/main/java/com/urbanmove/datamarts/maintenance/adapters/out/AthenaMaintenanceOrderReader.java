package com.urbanmove.datamarts.maintenance.adapters.out;

import com.urbanmove.datamarts.maintenance.domain.model.MaintenanceOrder;
import com.urbanmove.datamarts.maintenance.domain.model.MaintenanceOrderStatus;
import com.urbanmove.datamarts.maintenance.domain.model.MaintenanceProgress;
import com.urbanmove.datamarts.maintenance.ports.out.MaintenanceOrderReader;
import com.urbanmove.datamarts.shared.adapters.out.AthenaLakeReader;
import com.urbanmove.datamarts.shared.adapters.out.LakeQuery;
import com.urbanmove.datamarts.shared.adapters.out.LakeRow;
import java.util.List;

public record AthenaMaintenanceOrderReader(AthenaLakeReader lake)
    implements MaintenanceOrderReader {

  private static final LakeQuery ORDERS = LakeQuery.fromResource("/maintenance_events.sql");

  @Override
  public List<MaintenanceOrder> everyOrder() {
    return lake.read(ORDERS, AthenaMaintenanceOrderReader::toOrder);
  }

  private static MaintenanceOrder toOrder(LakeRow row) {
    return new MaintenanceOrder(
        row.text("order_id"),
        row.text("vehicle_id"),
        row.optionalText("task_type"),
        row.optionalText("reason"),
        row.optionalText("incident_id"),
        row.optionalText("zone_id"),
        row.optionalText("assigned_to"),
        progressOf(row));
  }

  private static MaintenanceProgress progressOf(LakeRow row) {
    return new MaintenanceProgress(
        row.optionalText("last_status").map(MaintenanceOrderStatus::ofLabel),
        row.optionalInstant("opened_at"),
        row.optionalInstant("started_at"),
        row.optionalInstant("ready_at"),
        row.optionalInstant("cancelled_at"),
        row.optionalInstant("completed_at"));
  }
}
