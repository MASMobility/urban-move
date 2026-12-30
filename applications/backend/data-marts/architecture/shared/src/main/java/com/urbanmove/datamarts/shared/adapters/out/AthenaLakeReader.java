package com.urbanmove.datamarts.shared.adapters.out;

import static java.util.stream.Collectors.toMap;

import com.urbanmove.shared.adapters.out.AthenaQueryRunner;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import software.amazon.awssdk.services.athena.AthenaClient;
import software.amazon.awssdk.services.athena.model.ColumnInfo;
import software.amazon.awssdk.services.athena.model.Datum;
import software.amazon.awssdk.services.athena.model.ResultSet;
import software.amazon.awssdk.services.athena.model.Row;

public record AthenaLakeReader(AthenaClient athena, AthenaQueryRunner queries, String database) {

  private static final int HEADER = 1;

  public <T> List<T> read(LakeQuery query, Function<LakeRow, T> toItem) {
    String queryId = queries.runToCompletion(query.with("database", database).template());
    return rowsOf(queryId).skip(HEADER).map(toItem).toList();
  }

  private Stream<LakeRow> rowsOf(String queryId) {
    return athena
        .getQueryResultsPaginator(request -> request.queryExecutionId(queryId))
        .stream()
        .flatMap(page -> rowsOf(page.resultSet()));
  }

  private static Stream<LakeRow> rowsOf(ResultSet page) {
    List<String> names = namesOf(page.resultSetMetadata().columnInfo());
    return page.rows().stream().map(row -> toLakeRow(names, row));
  }

  private static List<String> namesOf(List<ColumnInfo> columns) {
    return columns.stream().map(ColumnInfo::name).toList();
  }

  private static LakeRow toLakeRow(List<String> names, Row row) {
    List<String> values = row.data().stream().map(Datum::varCharValue).toList();
    return new LakeRow(presentValues(names, values));
  }

  private static Map<String, String> presentValues(List<String> names, List<String> values) {
    return IntStream.range(0, names.size())
        .boxed()
        .filter(column -> Objects.nonNull(values.get(column)))
        .collect(toMap(names::get, values::get));
  }
}
