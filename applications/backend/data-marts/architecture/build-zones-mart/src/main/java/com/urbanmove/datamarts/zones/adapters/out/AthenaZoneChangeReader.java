package com.urbanmove.datamarts.zones.adapters.out;

import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.datamarts.shared.adapters.out.AthenaLakeReader;
import com.urbanmove.datamarts.shared.adapters.out.LakeQuery;
import com.urbanmove.datamarts.shared.adapters.out.LakeRow;
import com.urbanmove.datamarts.zones.domain.model.ZoneChange;
import com.urbanmove.datamarts.zones.domain.model.ZoneChangeType;
import com.urbanmove.datamarts.zones.ports.out.ZoneChangeReader;
import com.urbanmove.shared.adapters.JsonDeserializer;
import java.time.LocalDate;
import java.util.List;

public record AthenaZoneChangeReader(AthenaLakeReader lake) implements ZoneChangeReader {

  private static final LakeQuery CHANGES = LakeQuery.fromResource("/zone-changes.sql");

  @Override
  public List<ZoneChange> changesOn(List<LocalDate> days) {
    return lake.read(CHANGES.onDays(days), AthenaZoneChangeReader::toChange);
  }

  private static ZoneChange toChange(LakeRow row) {
    JsonNode data = JsonDeserializer.read(row.text("data"));
    return new ZoneChange(
        row.text("zone_id"),
        data.path("version").asInt(),
        row.instant("occurred_at"),
        ZoneChangeType.ofLabel(data.path("changeType").asText()),
        ZoneDetailsParser.parse(data));
  }
}
