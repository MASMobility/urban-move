package com.urbanmove.datamarts.fleet.domain.model;

import java.time.Instant;

public record VehicleChange(
    String vehicleId, Instant changedAt, String zoneId, VehicleStatus status) {}
