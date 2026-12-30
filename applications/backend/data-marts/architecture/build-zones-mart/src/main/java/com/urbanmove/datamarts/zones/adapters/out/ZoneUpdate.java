package com.urbanmove.datamarts.zones.adapters.out;

import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toMap;

import com.urbanmove.datamarts.shared.adapters.out.DynamoDbItem;
import java.util.Map;
import java.util.stream.Stream;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

record ZoneUpdate(DynamoDbItem changes, String removed) {

  String expression() {
    return changed().map("#%1$s = :%1$s"::formatted).collect(joining(", ", "SET ", ""))
        + " REMOVE #" + removed;
  }

  Map<String, String> names() {
    return Stream.concat(changed(), Stream.of(removed)).collect(toMap("#"::concat, name -> name));
  }

  Map<String, AttributeValue> values() {
    return changed().collect(toMap(":"::concat, changes.attributes()::get));
  }

  private Stream<String> changed() {
    return changes.attributes().keySet().stream().sorted();
  }
}
