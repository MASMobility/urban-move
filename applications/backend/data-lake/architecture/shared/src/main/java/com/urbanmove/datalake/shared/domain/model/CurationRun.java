package com.urbanmove.datalake.shared.domain.model;

import java.time.Instant;

public record CurationRun(long sourceEvents, Instant startedAt) {}
