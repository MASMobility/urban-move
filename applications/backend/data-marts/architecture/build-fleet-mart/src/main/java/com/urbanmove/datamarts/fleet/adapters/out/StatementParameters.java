package com.urbanmove.datamarts.fleet.adapters.out;

import java.util.List;
import java.util.Map;
import software.amazon.awssdk.services.rdsdata.model.Field;
import software.amazon.awssdk.services.rdsdata.model.SqlParameter;

final class StatementParameters {

  private StatementParameters() {}

  static List<SqlParameter> of(Map<String, Object> values) {
    return values.entrySet().stream()
        .map(value -> parameter(value.getKey(), toField(value.getValue())))
        .toList();
  }

  private static SqlParameter parameter(String name, Field value) {
    return SqlParameter.builder().name(name).value(value).build();
  }

  private static Field toField(Object value) {
    return value instanceof Boolean flag
        ? Field.fromBooleanValue(flag)
        : Field.fromStringValue(value.toString());
  }
}
