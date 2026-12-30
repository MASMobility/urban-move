package com.urbanmove.shared.adapters.out;

import java.util.Map;
import java.util.Optional;
import software.amazon.awssdk.services.glue.GlueClient;
import software.amazon.awssdk.services.glue.model.EntityNotFoundException;
import software.amazon.awssdk.services.glue.model.Partition;
import software.amazon.awssdk.services.glue.model.PartitionInput;
import software.amazon.awssdk.services.glue.model.StorageDescriptor;

public record GluePartitionedTable(GlueClient glue, String database, String table) {

  public Optional<Map<String, String>> parametersOf(String partition) {
    try {
      return Optional.of(find(partition).parameters());
    } catch (EntityNotFoundException e) {
      return Optional.empty();
    }
  }

  public void publish(String partition, String location, Map<String, String> parameters) {
    updateOrCreate(
        partition,
        PartitionInput.builder()
            .values(partition)
            .storageDescriptor(storageAt(location))
            .parameters(parameters)
            .build());
  }

  private Partition find(String partition) {
    return glue.getPartition(
            request -> request.databaseName(database).tableName(table).partitionValues(partition))
        .partition();
  }

  private void updateOrCreate(String name, PartitionInput partition) {
    try {
      update(name, partition);
    } catch (EntityNotFoundException e) {
      create(partition);
    }
  }

  private void update(String name, PartitionInput partition) {
    glue.updatePartition(
        request ->
            request
                .databaseName(database)
                .tableName(table)
                .partitionValueList(name)
                .partitionInput(partition));
  }

  private void create(PartitionInput partition) {
    glue.createPartition(
        request -> request.databaseName(database).tableName(table).partitionInput(partition));
  }

  private StorageDescriptor storageAt(String location) {
    return glue.getTable(request -> request.databaseName(database).name(table))
        .table()
        .storageDescriptor()
        .copy(storage -> storage.location(location));
  }
}
