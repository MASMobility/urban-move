package com.urbanmove.datamarts.maintenance.domain.model;

import java.util.Optional;

public record MaintenanceOrder(
    String orderId,
    String vehicleId,
    Optional<String> taskType,
    Optional<String> reason,
    Optional<String> incidentId,
    Optional<String> zoneId,
    Optional<String> assignedTo,
    MaintenanceProgress progress) {}
