package com.urbanmove.datamarts.zones.domain.model;

import java.time.Instant;

public record ZoneChange(
    String zoneId, int version, Instant changedAt, ZoneChangeType type, ZoneDetails details) {}
