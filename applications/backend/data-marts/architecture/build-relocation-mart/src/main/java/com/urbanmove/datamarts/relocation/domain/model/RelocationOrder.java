package com.urbanmove.datamarts.relocation.domain.model;

import java.util.List;
import java.util.Optional;

public record RelocationOrder(
    String orderId,
    Optional<String> fromZoneId,
    Optional<String> toZoneId,
    Optional<String> source,
    Optional<String> hotspotEventId,
    List<String> vehicleIds,
    Optional<String> assignedCrew,
    RelocationProgress progress) {}
