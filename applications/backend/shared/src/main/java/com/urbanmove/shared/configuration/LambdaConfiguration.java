package com.urbanmove.shared.configuration;

import java.util.Map;
import java.util.Optional;

public record LambdaConfiguration(Map<String, String> environment) {

  public static LambdaConfiguration fromEnvironment() {
    return new LambdaConfiguration(System.getenv());
  }

  public String required(String name) {
    return optional(name)
        .orElseThrow(() -> new IllegalStateException("Missing environment variable " + name));
  }

  public long requiredNumber(String name) {
    return Long.parseLong(required(name));
  }

  public Optional<String> optional(String name) {
    return Optional.ofNullable(environment.get(name)).filter(value -> !value.isBlank());
  }
}
