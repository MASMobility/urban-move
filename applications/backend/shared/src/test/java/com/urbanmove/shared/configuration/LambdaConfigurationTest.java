package com.urbanmove.shared.configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LambdaConfigurationTest {

  private final LambdaConfiguration configuration =
      new LambdaConfiguration(Map.of("BUCKET_DATALAKE", "lake", "EMPTY", " "));

  @Test
  void aMissingRequiredVariableIsNamedInTheError() {
    assertEquals("lake", configuration.required("BUCKET_DATALAKE"));

    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> configuration.required("LAKE_DATABASE"));
    assertTrue(error.getMessage().contains("LAKE_DATABASE"));
  }

  @Test
  void anEmptyVariableCountsAsMissing() {
    assertTrue(configuration.optional("EMPTY").isEmpty());
  }

  @Test
  void variablesWithTheSamePrefixAreReadTogetherInOrder() {
    LambdaConfiguration builders =
        new LambdaConfiguration(
            Map.of("FUNCTION_BUILD_B", "b", "FUNCTION_BUILD_A", "a", "FUNCTION_OTHER", "c"));

    assertEquals(List.of("a", "b"), builders.allStartingWith("FUNCTION_BUILD_"));
  }
}
