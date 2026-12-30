package com.urbanmove.datamarts.zones.domain.model;

import java.util.Optional;

public record ZoneRestriction(
    String restrictionId,
    RestrictionType type,
    Optional<String> name,
    String geometry,
    Optional<WeeklySchedule> schedule) {}
