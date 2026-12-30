package com.urbanmove.datamarts.zones.adapters.out;

import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.datamarts.zones.domain.model.RestrictionType;
import com.urbanmove.datamarts.zones.domain.model.WeeklySchedule;
import com.urbanmove.datamarts.zones.domain.model.ZoneDetails;
import com.urbanmove.datamarts.zones.domain.model.ZoneRestriction;
import java.util.List;
import java.util.Optional;

final class ZoneDetailsParser {

  private ZoneDetailsParser() {}

  static ZoneDetails parse(JsonNode zone) {
    return new ZoneDetails(
        field(zone, "kind").map(JsonNode::asText),
        field(zone, "name").map(JsonNode::asText),
        field(zone, "parentZoneId").map(JsonNode::asText),
        field(zone, "capacity").map(JsonNode::asInt),
        field(zone, "geometry").map(JsonNode::toString),
        field(zone, "restrictions").map(ZoneDetailsParser::parseRestrictions));
  }

  private static List<ZoneRestriction> parseRestrictions(JsonNode restrictions) {
    return restrictions.valueStream().map(ZoneDetailsParser::parseRestriction).toList();
  }

  private static ZoneRestriction parseRestriction(JsonNode restriction) {
    return new ZoneRestriction(
        restriction.path("restrictionId").asText(),
        RestrictionType.ofLabel(restriction.path("type").asText()),
        field(restriction, "name").map(JsonNode::asText),
        restriction.path("geometry").toString(),
        field(restriction, "schedule").map(ZoneDetailsParser::parseSchedule));
  }

  private static WeeklySchedule parseSchedule(JsonNode schedule) {
    return new WeeklySchedule(
        schedule.path("days").valueStream().map(JsonNode::asText).toList(),
        schedule.path("from").asText(),
        schedule.path("to").asText());
  }

  private static Optional<JsonNode> field(JsonNode json, String name) {
    return Optional.of(json.path(name)).filter(value -> !value.isMissingNode() && !value.isNull());
  }
}
