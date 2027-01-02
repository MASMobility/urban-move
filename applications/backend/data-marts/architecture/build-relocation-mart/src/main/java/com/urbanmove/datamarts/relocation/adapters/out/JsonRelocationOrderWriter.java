package com.urbanmove.datamarts.relocation.adapters.out;

import com.urbanmove.datamarts.relocation.domain.model.RelocationOrder;
import com.urbanmove.datamarts.relocation.domain.model.RelocationProgress;
import com.urbanmove.datamarts.relocation.domain.rules.RelocationOrderRules;
import com.urbanmove.datamarts.relocation.ports.out.RelocationOrderWriter;
import com.urbanmove.datamarts.shared.adapters.out.JsonRow;
import com.urbanmove.datamarts.shared.adapters.out.JsonRowWriter;
import com.urbanmove.datamarts.shared.domain.model.MartTable;
import com.urbanmove.shared.adapters.JsonSerializer;
import java.time.Instant;
import java.util.List;

public record JsonRelocationOrderWriter(JsonRowWriter rows) implements RelocationOrderWriter {

  @Override
  public void write(MartTable table, Instant run, List<RelocationOrder> orders) {
    rows.write(table, run, orders.stream().map(JsonRelocationOrderWriter::toRow).toList());
  }

  private static JsonRow toRow(RelocationOrder order) {
    RelocationProgress progress = order.progress();
    return new JsonRow()
        .text("order_id", order.orderId())
        .optionalText("from_zone_id", order.fromZoneId())
        .optionalText("to_zone_id", order.toZoneId())
        .optionalText("source", order.source())
        .optionalText("hotspot_event_id", order.hotspotEventId())
        .text("vehicle_ids", JsonSerializer.write(order.vehicleIds()))
        .number("vehicle_count", order.vehicleIds().size())
        .text("status", RelocationOrderRules.status(progress).label())
        .optionalText("assigned_crew", order.assignedCrew())
        .optionalTimestamp("created_at", progress.createdAt())
        .optionalTimestamp("assigned_at", progress.assignedAt())
        .optionalTimestamp("started_at", progress.startedAt())
        .optionalTimestamp("closed_at", RelocationOrderRules.closedAt(progress))
        .optionalNumber("minutes_until_started", RelocationOrderRules.minutesUntilStarted(progress))
        .optionalNumber("minutes_moving", RelocationOrderRules.minutesMoving(progress));
  }
}
