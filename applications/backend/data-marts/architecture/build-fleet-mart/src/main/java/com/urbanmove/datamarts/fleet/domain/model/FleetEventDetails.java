package com.urbanmove.datamarts.fleet.domain.model;

import java.util.Optional;

public record FleetEventDetails(
    Optional<String> zoneId,
    Optional<String> status,
    Optional<String> reason,
    Optional<String> taskType) {}
