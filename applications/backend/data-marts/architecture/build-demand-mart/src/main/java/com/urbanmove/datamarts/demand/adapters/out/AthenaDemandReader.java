package com.urbanmove.datamarts.demand.adapters.out;

import com.urbanmove.datamarts.demand.domain.model.DemandCount;
import com.urbanmove.datamarts.demand.domain.model.VehicleMovements;
import com.urbanmove.datamarts.demand.domain.model.ZoneHour;
import com.urbanmove.datamarts.demand.ports.out.DemandReader;
import com.urbanmove.datamarts.shared.adapters.out.AthenaLakeReader;
import com.urbanmove.datamarts.shared.adapters.out.LakeQuery;
import com.urbanmove.datamarts.shared.adapters.out.LakeRow;
import java.time.LocalDate;
import java.util.List;

public record AthenaDemandReader(AthenaLakeReader lake) implements DemandReader {

  private static final LakeQuery DEMAND = LakeQuery.fromResource("/demand.sql");

  @Override
  public List<DemandCount> countsOn(List<LocalDate> days) {
    return lake.read(DEMAND.onDays(days), AthenaDemandReader::toCount);
  }

  private static DemandCount toCount(LakeRow row) {
    return new DemandCount(
        new ZoneHour(row.text("zone_id"), row.text("hour")),
        row.text("vehicle_type"),
        new VehicleMovements(
            row.wholeNumber("reservations"),
            row.wholeNumber("departures"),
            row.wholeNumber("arrivals"),
            row.wholeNumber("alerts")));
  }
}
