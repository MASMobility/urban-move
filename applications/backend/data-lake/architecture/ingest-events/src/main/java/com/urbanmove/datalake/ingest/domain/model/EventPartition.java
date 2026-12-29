package com.urbanmove.datalake.ingest.domain.model;

import java.time.LocalDate;

public record EventPartition(LocalDate day, String eventType) {}
