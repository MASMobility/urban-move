package com.urbanmove.datalake.validate.adapters.out;

import static java.util.stream.Collectors.toUnmodifiableMap;

import com.fasterxml.jackson.databind.JsonNode;
import com.networknt.schema.ExecutionContext;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import com.urbanmove.datalake.validate.domain.model.CheckedEvent;
import com.urbanmove.datalake.validate.ports.out.EventChecker;
import com.urbanmove.shared.adapters.JsonDeserializer;
import com.urbanmove.shared.adapters.ResourceReader;
import java.time.DateTimeException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

public record SchemaEventChecker(Map<String, Schema> schemasByType) implements EventChecker {

  private static final String RESOURCE = "/contracts/events.schema.json";
  private static final String DEFINITION = "#/$defs/";

  public static SchemaEventChecker load() {
    return from(JsonDeserializer.read(ResourceReader.read(RESOURCE)));
  }

  @Override
  public CheckedEvent check(String line) {
    JsonNode event = JsonDeserializer.read(line);
    List<String> problems = problemsOf(event);
    return problems.isEmpty()
        ? trustedIfReadable(line, event)
        : CheckedEventParser.rejected(line, event, problems);
  }

  private static CheckedEvent trustedIfReadable(String line, JsonNode event) {
    try {
      return CheckedEventParser.trusted(event);
    } catch (DateTimeException e) {
      return CheckedEventParser.rejected(line, event, List.of(e.getMessage()));
    }
  }

  private List<String> problemsOf(JsonNode event) {
    String type = event.path("detail-type").asText();
    return Optional.ofNullable(schemasByType.get(type))
        .map(schema -> problemsOf(event, schema))
        .orElseGet(() -> List.of("unknown event type '%s'".formatted(type)));
  }

  private static List<String> problemsOf(JsonNode event, Schema schema) {
    return schema.validate(event, SchemaEventChecker::alsoCheckFormats).stream()
        .map(Object::toString)
        .toList();
  }

  private static void alsoCheckFormats(ExecutionContext execution) {
    execution.executionConfig(config -> config.formatAssertionsEnabled(true));
  }

  private static SchemaEventChecker from(JsonNode contract) {
    SchemaRegistry registry = registryWith(contract);
    Function<String, Schema> schemaOf = type -> schemaAt(registry, idOf(contract), type);
    return new SchemaEventChecker(
        typesIn(contract).collect(toUnmodifiableMap(Function.identity(), schemaOf)));
  }

  private static SchemaRegistry registryWith(JsonNode contract) {
    return SchemaRegistry.withDefaultDialect(
        SpecificationVersion.DRAFT_2020_12,
        registry -> registry.schemas(Map.of(idOf(contract), contract.toString())));
  }

  private static Schema schemaAt(SchemaRegistry registry, String contractId, String type) {
    Schema schema = registry.getSchema(SchemaLocation.of(contractId + DEFINITION + type));
    schema.initializeValidators();
    return schema;
  }

  private static String idOf(JsonNode contract) {
    return contract.path("$id").asText();
  }

  private static Stream<String> typesIn(JsonNode contract) {
    return contract.path("oneOf").valueStream()
        .map(option -> option.path("$ref").asText())
        .map(reference -> reference.substring(DEFINITION.length()));
  }
}
