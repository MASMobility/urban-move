package com.urbanmove.datamarts.maintenance.adapters.out;

import com.urbanmove.datamarts.maintenance.domain.model.MaintenanceOrder;
import com.urbanmove.datamarts.maintenance.domain.model.MaintenanceProgress;
import com.urbanmove.datamarts.maintenance.domain.rules.MaintenanceOrderRules;
import com.urbanmove.datamarts.maintenance.ports.out.MaintenanceOrderWriter;
import com.urbanmove.datamarts.shared.adapters.out.JsonRow;
import com.urbanmove.datamarts.shared.adapters.out.JsonRowWriter;
import com.urbanmove.datamarts.shared.domain.model.MartTable;
import java.time.Instant;
import java.util.List;

public record JsonMaintenanceOrderWriter(JsonRowWriter rows) implements MaintenanceOrderWriter {

  @Override
  public void write(MartTable table, Instant run, List<MaintenanceOrder> orders) {
    rows.write(table, run, orders.stream().map(JsonMaintenanceOrderWriter::toRow).toList());
  }

  private static JsonRow toRow(MaintenanceOrder order) {
    MaintenanceProgress progress = order.progress();
    return new JsonRow()
        .text("order_id", order.orderId())
        .text("vehicle_id", order.vehicleId())
        .optionalText("task_type", order.taskType())
        .optionalText("reason", order.reason())
        .optionalText("incident_id", order.incidentId())
        .optionalText("zone_id", order.zoneId())
        .text("status", MaintenanceOrderRules.status(progress).label())
        .optionalText("assigned_to", order.assignedTo())
        .optionalTimestamp("opened_at", progress.openedAt())
        .optionalTimestamp("started_at", progress.startedAt())
        .optionalTimestamp("ready_at", progress.readyAt())
        .optionalTimestamp("closed_at", MaintenanceOrderRules.closedAt(progress))
        .optionalNumber(
            "minutes_out_of_service", MaintenanceOrderRules.minutesOutOfService(progress));
  }
}
