package com.urbanmove.datalake.shared.adapters.out;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.datalake.shared.domain.model.CuratedDataset;
import com.urbanmove.datalake.shared.domain.model.CurationRun;
import com.urbanmove.shared.adapters.out.GluePartitionedTable;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.glue.GlueClient;
import software.amazon.awssdk.services.glue.model.CreatePartitionRequest;
import software.amazon.awssdk.services.glue.model.CreatePartitionResponse;
import software.amazon.awssdk.services.glue.model.EntityNotFoundException;
import software.amazon.awssdk.services.glue.model.GetPartitionRequest;
import software.amazon.awssdk.services.glue.model.GetPartitionResponse;
import software.amazon.awssdk.services.glue.model.GetTableRequest;
import software.amazon.awssdk.services.glue.model.GetTableResponse;
import software.amazon.awssdk.services.glue.model.PartitionInput;
import software.amazon.awssdk.services.glue.model.UpdatePartitionRequest;
import software.amazon.awssdk.services.glue.model.UpdatePartitionResponse;

class GlueCuratedCatalogTest {

  private static final LocalDate DAY = LocalDate.of(2026, 12, 13);
  private static final CurationRun FIRST =
      new CurationRun(10, Instant.parse("2026-12-13T10:00:00Z"));
  private static final CurationRun SECOND =
      new CurationRun(25, Instant.parse("2026-12-13T10:15:00Z"));

  private final FakeGlueClient glue = new FakeGlueClient();
  private final GlueCuratedCatalog catalog =
      new GlueCuratedCatalog(
          new GluePartitionedTable(glue, "urbanmove_test", "curated_events"),
          new LakeAddress("lake", CuratedDataset.EVENTS));

  @Test
  void aDayThatWasNeverCuratedIsNotFound() {
    assertEquals(Optional.empty(), catalog.find(DAY));
  }

  @Test
  void theFirstRebuildCreatesThePartitionAndTheNextOnesReplaceIt() {
    catalog.publish(DAY, FIRST);
    assertEquals(Optional.of(FIRST), catalog.find(DAY));

    catalog.publish(DAY, SECOND);
    assertEquals(Optional.of(SECOND), catalog.find(DAY));
    assertEquals(1, glue.partitions.size());
  }

  @Test
  void thePartitionPointsToTheFolderOfTheRun() {
    catalog.publish(DAY, FIRST);

    assertEquals(
        "s3://lake/curated/events/day=2026-12-13/run=20261213T100000.000Z/",
        glue.partitions.get(List.of("2026-12-13")).storageDescriptor().location());
  }

  @Test
  void thePartitionIsReadWithTheFormatOfTheTable() {
    catalog.publish(DAY, FIRST);

    assertEquals(
        "ParquetInputFormat",
        glue.partitions.get(List.of("2026-12-13")).storageDescriptor().inputFormat());
  }

  private static final class FakeGlueClient implements GlueClient {
    final Map<List<String>, PartitionInput> partitions = new HashMap<>();

    @Override
    public GetTableResponse getTable(GetTableRequest request) {
      return GetTableResponse.builder()
          .table(
              table ->
                  table.storageDescriptor(
                      storage -> storage.inputFormat("ParquetInputFormat").location("s3://lake/")))
          .build();
    }

    @Override
    public GetPartitionResponse getPartition(GetPartitionRequest request) {
      PartitionInput found = existing(request.partitionValues());
      return GetPartitionResponse.builder()
          .partition(
              partition ->
                  partition
                      .storageDescriptor(found.storageDescriptor())
                      .parameters(found.parameters()))
          .build();
    }

    @Override
    public UpdatePartitionResponse updatePartition(UpdatePartitionRequest request) {
      existing(request.partitionValueList());
      partitions.put(request.partitionValueList(), request.partitionInput());
      return UpdatePartitionResponse.builder().build();
    }

    @Override
    public CreatePartitionResponse createPartition(CreatePartitionRequest request) {
      partitions.put(request.partitionInput().values(), request.partitionInput());
      return CreatePartitionResponse.builder().build();
    }

    private PartitionInput existing(List<String> values) {
      return Optional.ofNullable(partitions.get(values))
          .orElseThrow(() -> EntityNotFoundException.builder().message("no partition").build());
    }

    @Override
    public String serviceName() {
      return "glue";
    }

    @Override
    public void close() {}
  }
}
