package com.urbanmove.datalake.curate.adapters.out;

import com.urbanmove.datalake.curate.domain.model.CurationRun;
import com.urbanmove.datalake.curate.ports.out.CuratedCatalog;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import software.amazon.awssdk.services.glue.GlueClient;
import software.amazon.awssdk.services.glue.model.EntityNotFoundException;
import software.amazon.awssdk.services.glue.model.Partition;
import software.amazon.awssdk.services.glue.model.PartitionInput;
import software.amazon.awssdk.services.glue.model.StorageDescriptor;

public record GlueCuratedCatalog(GlueClient glue, String database, LakeAddress lake)
    implements CuratedCatalog {

  private static final String TABLE = "curated_events";
  private static final String SOURCE_EVENTS = "source_events";
  private static final String STARTED_AT = "started_at";

  @Override
  public Optional<CurationRun> find(LocalDate day) {
    try {
      return Optional.of(toRun(partitionOf(day)));
    } catch (EntityNotFoundException e) {
      return Optional.empty();
    }
  }

  @Override
  public void publish(LocalDate day, CurationRun run) {
    updateOrCreate(day, toPartition(day, run));
  }

  private void updateOrCreate(LocalDate day, PartitionInput partition) {
    try {
      update(day, partition);
    } catch (EntityNotFoundException e) {
      create(partition);
    }
  }

  private void update(LocalDate day, PartitionInput partition) {
    glue.updatePartition(
        request ->
            request
                .databaseName(database)
                .tableName(TABLE)
                .partitionValueList(day.toString())
                .partitionInput(partition));
  }

  private void create(PartitionInput partition) {
    glue.createPartition(
        request -> request.databaseName(database).tableName(TABLE).partitionInput(partition));
  }

  private Partition partitionOf(LocalDate day) {
    return glue.getPartition(
            request ->
                request.databaseName(database).tableName(TABLE).partitionValues(day.toString()))
        .partition();
  }

  private static CurationRun toRun(Partition partition) {
    return new CurationRun(
        Long.parseLong(partition.parameters().get(SOURCE_EVENTS)),
        Instant.parse(partition.parameters().get(STARTED_AT)));
  }

  private PartitionInput toPartition(LocalDate day, CurationRun run) {
    return PartitionInput.builder()
        .values(day.toString())
        .storageDescriptor(storageAt(lake.of(day, run)))
        .parameters(parametersOf(run))
        .build();
  }

  private StorageDescriptor storageAt(String location) {
    return glue.getTable(request -> request.databaseName(database).name(TABLE))
        .table()
        .storageDescriptor()
        .copy(storage -> storage.location(location));
  }

  private static Map<String, String> parametersOf(CurationRun run) {
    return Map.of(
        SOURCE_EVENTS, Long.toString(run.sourceEvents()),
        STARTED_AT, run.startedAt().toString());
  }
}
