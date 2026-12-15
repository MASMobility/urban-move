package com.urbanmove.shared.adapters;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.stream.Collectors;

public final class JsonSerializer {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  private JsonSerializer() {}

  public static String write(Object value) {
    try {
      return MAPPER.writeValueAsString(value);
    } catch (JsonProcessingException e) {
      throw new IllegalArgumentException("Cannot be written as JSON: " + e.getMessage(), e);
    }
  }

  public static String writeLines(List<?> values) {
    return values.stream().map(JsonSerializer::write).collect(Collectors.joining("\n"));
  }
}
