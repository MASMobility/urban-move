package com.urbanmove.datalake.curate.domain.model;

import java.time.Instant;

public record CurationRun(long sourceEvents, Instant startedAt) {}
