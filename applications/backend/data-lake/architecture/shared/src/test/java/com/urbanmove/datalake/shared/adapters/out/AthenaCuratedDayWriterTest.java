package com.urbanmove.datalake.shared.adapters.out;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.urbanmove.datalake.shared.domain.model.CuratedDataset;
import com.urbanmove.datalake.shared.domain.model.CurationRun;
import com.urbanmove.shared.adapters.out.AthenaQueryRunner;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.athena.AthenaClient;
import software.amazon.awssdk.services.athena.model.GetQueryExecutionRequest;
import software.amazon.awssdk.services.athena.model.GetQueryExecutionResponse;
import software.amazon.awssdk.services.athena.model.QueryExecutionState;
import software.amazon.awssdk.services.athena.model.StartQueryExecutionRequest;
import software.amazon.awssdk.services.athena.model.StartQueryExecutionResponse;

class AthenaCuratedDayWriterTest {

  @Test
  void theFilesOfADayGoToTheFolderOfItsRun() {
    SuccessfulAthenaClient athena = new SuccessfulAthenaClient();
    CurationRun run = new CurationRun(3, Instant.parse("2026-12-13T10:00:00Z"));

    new AthenaCuratedDayWriter(
            new AthenaQueryRunner(athena, "lake-workgroup", Duration.ZERO),
            new CurateDayQuery("WHERE day = '{{day}}' TO '{{destination}}'", "urbanmove_test"),
            new LakeAddress("lake", CuratedDataset.EVENTS))
        .write(LocalDate.of(2026, 12, 13), run);

    assertTrue(athena.sql.contains("WHERE day = '2026-12-13'"));
    assertTrue(
        athena.sql.contains(
            "TO 's3://lake/curated/events/day=2026-12-13/run=20261213T100000.000Z/'"));
  }

  private static final class SuccessfulAthenaClient implements AthenaClient {

    String sql;

    @Override
    public StartQueryExecutionResponse startQueryExecution(StartQueryExecutionRequest request) {
      sql = request.queryString();
      return StartQueryExecutionResponse.builder().queryExecutionId("query-1").build();
    }

    @Override
    public GetQueryExecutionResponse getQueryExecution(GetQueryExecutionRequest request) {
      return GetQueryExecutionResponse.builder()
          .queryExecution(
              query -> query.status(status -> status.state(QueryExecutionState.SUCCEEDED)))
          .build();
    }

    @Override
    public String serviceName() {
      return "athena";
    }

    @Override
    public void close() {}
  }
}
