package com.urbanmove.datamarts.shared;

import com.urbanmove.datamarts.shared.adapters.out.AthenaLakeReader;
import com.urbanmove.shared.adapters.out.AthenaQueryRunner;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import software.amazon.awssdk.services.athena.AthenaClient;
import software.amazon.awssdk.services.athena.model.ColumnInfo;
import software.amazon.awssdk.services.athena.model.Datum;
import software.amazon.awssdk.services.athena.model.GetQueryExecutionRequest;
import software.amazon.awssdk.services.athena.model.GetQueryExecutionResponse;
import software.amazon.awssdk.services.athena.model.GetQueryResultsRequest;
import software.amazon.awssdk.services.athena.model.GetQueryResultsResponse;
import software.amazon.awssdk.services.athena.model.QueryExecutionState;
import software.amazon.awssdk.services.athena.model.Row;
import software.amazon.awssdk.services.athena.model.StartQueryExecutionRequest;
import software.amazon.awssdk.services.athena.model.StartQueryExecutionResponse;

public final class FakeAthenaClient implements AthenaClient {

  private static final int ROWS_PER_PAGE = 2;

  public final List<String> queries = new ArrayList<>();
  private final List<List<String>> lines = new ArrayList<>();

  public FakeAthenaClient(String... columns) {
    lines.add(List.of(columns));
  }

  public FakeAthenaClient row(String... values) {
    lines.add(Stream.of(values).toList());
    return this;
  }

  public AthenaLakeReader lakeReader() {
    return new AthenaLakeReader(this, queryRunner(), "lake");
  }

  public AthenaQueryRunner queryRunner() {
    return new AthenaQueryRunner(this, "workgroup", Duration.ZERO);
  }

  @Override
  public StartQueryExecutionResponse startQueryExecution(StartQueryExecutionRequest request) {
    queries.add(request.queryString());
    return StartQueryExecutionResponse.builder().queryExecutionId("query-1").build();
  }

  @Override
  public GetQueryExecutionResponse getQueryExecution(GetQueryExecutionRequest request) {
    return GetQueryExecutionResponse.builder()
        .queryExecution(query -> query.status(end -> end.state(QueryExecutionState.SUCCEEDED)))
        .build();
  }

  @Override
  public GetQueryResultsResponse getQueryResults(GetQueryResultsRequest request) {
    int from = request.nextToken() == null ? 0 : Integer.parseInt(request.nextToken());
    int to = Math.min(from + ROWS_PER_PAGE, lines.size());
    return GetQueryResultsResponse.builder()
        .resultSet(
            page ->
                page.resultSetMetadata(metadata -> metadata.columnInfo(columns()))
                    .rows(IntStream.range(from, to).mapToObj(this::toRow).toList()))
        .nextToken(to < lines.size() ? Integer.toString(to) : null)
        .build();
  }

  private List<ColumnInfo> columns() {
    return lines.getFirst().stream()
        .map(name -> ColumnInfo.builder().name(name).type("varchar").build())
        .toList();
  }

  private Row toRow(int line) {
    List<Datum> values =
        lines.get(line).stream()
            .map(value -> Datum.builder().varCharValue(value).build())
            .toList();
    return Row.builder().data(values).build();
  }

  @Override
  public String serviceName() {
    return "athena";
  }

  @Override
  public void close() {}
}
