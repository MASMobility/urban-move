package com.urbanmove.datamarts.shared.adapters.out;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

public final class DynamoDbItem {

  private final Map<String, AttributeValue> attributes = new HashMap<>();

  public DynamoDbItem text(String name, Object value) {
    attributes.put(name, AttributeValue.fromS(value.toString()));
    return this;
  }

  public DynamoDbItem optionalText(String name, Optional<?> value) {
    value.ifPresent(present -> text(name, present));
    return this;
  }

  public DynamoDbItem number(String name, Number value) {
    attributes.put(name, AttributeValue.fromN(value.toString()));
    return this;
  }

  public DynamoDbItem optionalNumber(String name, Optional<? extends Number> value) {
    value.ifPresent(present -> number(name, present));
    return this;
  }

  public DynamoDbItem group(String name, DynamoDbItem value) {
    attributes.put(name, AttributeValue.fromM(value.attributes()));
    return this;
  }

  public Map<String, AttributeValue> attributes() {
    return Map.copyOf(attributes);
  }
}
