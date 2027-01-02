package com.urbanmove.datamarts.maintenance.domain.model;

import java.time.Instant;
import java.util.Optional;

public record MaintenanceProgress(
    Optional<MaintenanceOrderStatus> lastUpdate,
    Optional<Instant> openedAt,
    Optional<Instant> startedAt,
    Optional<Instant> readyAt,
    Optional<Instant> cancelledAt,
    Optional<Instant> completedAt) {}
