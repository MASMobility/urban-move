package com.urbanmove.datamarts.relocation.adapters.out;

import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.datamarts.relocation.domain.model.RelocationOrder;
import com.urbanmove.datamarts.relocation.domain.model.RelocationOrderStatus;
import com.urbanmove.datamarts.relocation.domain.model.RelocationProgress;
import com.urbanmove.datamarts.relocation.ports.out.RelocationOrderReader;
import com.urbanmove.datamarts.shared.adapters.out.AthenaLakeReader;
import com.urbanmove.datamarts.shared.adapters.out.LakeQuery;
import com.urbanmove.datamarts.shared.adapters.out.LakeRow;
import com.urbanmove.shared.adapters.JsonDeserializer;
import java.util.List;
import java.util.stream.StreamSupport;

public record AthenaRelocationOrderReader(AthenaLakeReader lake) implements RelocationOrderReader {

  private static final LakeQuery ORDERS = LakeQuery.fromResource("/relocation_events.sql");

  @Override
  public List<RelocationOrder> everyOrder() {
    return lake.read(ORDERS, AthenaRelocationOrderReader::toOrder);
  }

  private static RelocationOrder toOrder(LakeRow row) {
    return new RelocationOrder(
        row.text("order_id"),
        row.optionalText("from_zone_id"),
        row.optionalText("to_zone_id"),
        row.optionalText("source"),
        row.optionalText("hotspot_event_id"),
        textsIn(row.text("vehicle_ids")),
        row.optionalText("assigned_crew"),
        progressOf(row));
  }

  private static RelocationProgress progressOf(LakeRow row) {
    return new RelocationProgress(
        row.optionalText("last_status").map(RelocationOrderStatus::ofLabel),
        row.optionalInstant("created_at"),
        row.optionalInstant("assigned_at"),
        row.optionalInstant("started_at"),
        row.optionalInstant("cancelled_at"),
        row.optionalInstant("completed_at"));
  }

  private static List<String> textsIn(String jsonArray) {
    return StreamSupport.stream(JsonDeserializer.read(jsonArray).spliterator(), false)
        .map(JsonNode::asText)
        .toList();
  }
}
