package com.urbanmove.datamarts.zones.domain.model;

import java.util.List;
import java.util.Optional;

public record ZoneDetails(
    Optional<String> kind,
    Optional<String> name,
    Optional<String> parentZoneId,
    Optional<Integer> capacity,
    Optional<String> geometry,
    Optional<List<ZoneRestriction>> restrictions) {}
