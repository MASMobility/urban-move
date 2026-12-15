package com.urbanmove.shared.configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
}
