package com.urbanmove.datamarts.fleet.adapters.out;

import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.datamarts.fleet.domain.model.FleetEvent;
import com.urbanmove.datamarts.fleet.domain.model.FleetEventDetails;
import com.urbanmove.datamarts.fleet.domain.model.VehicleIdentity;
import com.urbanmove.datamarts.fleet.ports.out.FleetEventReader;
import com.urbanmove.datamarts.shared.adapters.out.AthenaLakeReader;
import com.urbanmove.datamarts.shared.adapters.out.LakeQuery;
import com.urbanmove.datamarts.shared.adapters.out.LakeRow;
import com.urbanmove.shared.adapters.JsonDeserializer;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

public record AthenaFleetEventReader(AthenaLakeReader lake) implements FleetEventReader {

  private static final LakeQuery EVENTS = LakeQuery.fromResource("/fleet-events.sql");

  @Override
  public List<FleetEvent> inOrderBetween(LocalDate firstDay, LocalDate lastDay) {
    LakeQuery query =
        EVENTS.with("first_day", firstDay.toString()).with("last_day", lastDay.toString());
    return lake.read(query, AthenaFleetEventReader::toEvents).stream()
        .flatMap(Function.identity())
        .toList();
  }

  private static Stream<FleetEvent> toEvents(LakeRow row) {
    return vehiclesIn(row).map(vehicleId -> toEvent(vehicleId, row));
  }

  private static Stream<String> vehiclesIn(LakeRow row) {
    return row.optionalText("vehicle_ids")
        .map(AthenaFleetEventReader::textsIn)
        .orElseGet(() -> Stream.of(row.text("vehicle_id")));
  }

  private static Stream<String> textsIn(String jsonList) {
    return StreamSupport.stream(JsonDeserializer.read(jsonList).spliterator(), false)
        .map(JsonNode::asText);
  }

  private static FleetEvent toEvent(String vehicleId, LakeRow row) {
    return new FleetEvent(
        vehicleId,
        row.text("event_type"),
        row.instant("occurred_at"),
        detailsOf(row),
        purchasedIn(row));
  }

  private static FleetEventDetails detailsOf(LakeRow row) {
    return new FleetEventDetails(
        row.optionalText("zone_id"),
        row.optionalText("status"),
        row.optionalText("reason"),
        row.optionalText("task_type"));
  }

  private static Optional<VehicleIdentity> purchasedIn(LakeRow row) {
    return row.optionalText("purchased_on").map(purchasedOn -> identityOf(row, purchasedOn));
  }

  private static VehicleIdentity identityOf(LakeRow row, String purchasedOn) {
    return new VehicleIdentity(
        row.text("vehicle_id"),
        row.text("vehicle_type"),
        row.text("model"),
        row.text("serial_number"),
        LocalDate.parse(purchasedOn));
  }
}
