package com.urbanmove.datamarts.rides.adapters.out;

import com.urbanmove.datamarts.rides.domain.model.FinishedRide;
import com.urbanmove.datamarts.rides.ports.out.RideReader;
import com.urbanmove.datamarts.shared.adapters.out.AthenaLakeReader;
import com.urbanmove.datamarts.shared.adapters.out.LakeQuery;
import com.urbanmove.datamarts.shared.adapters.out.LakeRow;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record AthenaRideReader(AthenaLakeReader lake) implements RideReader {

  private static final LakeQuery RIDES = LakeQuery.fromResource("/finished-rides.sql");

  @Override
  public List<FinishedRide> finishedOn(List<LocalDate> days) {
    return lake.read(RIDES.onDays(days), AthenaRideReader::toRide);
  }

  private static FinishedRide toRide(LakeRow row) {
    return new FinishedRide(
        row.text("ride_id"),
        row.text("from_zone_id"),
        row.text("to_zone_id"),
        row.text("vehicle_id"),
        row.text("user_id"),
        Instant.parse(row.text("started_at")),
        Instant.parse(row.text("finished_at")),
        row.number("duration_min"),
        row.wholeNumber("cost_cents"),
        row.optionalNumber("distance_km"));
  }
}
