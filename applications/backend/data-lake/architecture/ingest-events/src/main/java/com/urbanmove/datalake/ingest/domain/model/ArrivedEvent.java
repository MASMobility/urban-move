package com.urbanmove.datalake.ingest.domain.model;

public record ArrivedEvent(String deliveryId, EventPartition partition, String line) {}
