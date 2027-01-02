package com.urbanmove.datamarts.relocation.domain.model;

import java.time.Instant;
import java.util.Optional;

public record RelocationProgress(
    Optional<RelocationOrderStatus> lastUpdate,
    Optional<Instant> createdAt,
    Optional<Instant> assignedAt,
    Optional<Instant> startedAt,
    Optional<Instant> cancelledAt,
    Optional<Instant> completedAt) {}
