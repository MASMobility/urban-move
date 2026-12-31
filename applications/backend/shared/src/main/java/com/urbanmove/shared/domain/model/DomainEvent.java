package com.urbanmove.shared.domain.model;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

public record DomainEvent(
    String id,
    String type,
    Instant occurredAt,
    String correlationId,
    Optional<String> causationId,
    Map<String, Object> data) {}
