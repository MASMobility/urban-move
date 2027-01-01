package com.urbanmove.quality;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class HexagonalStructureTest {

  private static final Path BACKEND = Path.of("..");
  private static final Pattern QUALIFIED_NAME =
      Pattern.compile("\\b(?:java|javax|com|org|software|io)(?:\\.\\w+)+");
  private static final String OURS = "com\\.urbanmove\\.(?:(?:datalake|datamarts)\\.)?\\w+\\.";
  private static final String MODULE = "com/urbanmove/((datalake|datamarts)/)?\\w+/";
  private static final String KNOWN_LAYER =
      MODULE
          + "(domain/(model|rules)|ports/(in|out)|application|adapters(/(in(/[a-z]+)?|out))?|configuration)/\\w+\\.java";

  @Test
  void everyClassIsInALayer() {
    List<String> strays =
        sources()
            .map(HexagonalStructureTest::pathInPackage)
            .filter(HexagonalStructureTest::isStray)
            .toList();

    assertEquals(List.of(), strays);
  }

  @ParameterizedTest(name = "{0} only uses {1}")
  @CsvSource({
    "domain, domain",
    "ports, domain|ports",
    "application, domain|ports|application",
  })
  void theInsideDoesNotKnowTheOutside(String layer, String allowed) {
    Pattern accepted = Pattern.compile("java\\..*|" + OURS + "(" + allowed + ")\\..*");

    assertEquals(List.of(), namesUsedIn(layer, name -> !accepted.matcher(name).matches()));
  }

  @ParameterizedTest(name = "adapters/{0} does not use adapters/{1}")
  @CsvSource({"in, out", "out, in"})
  void theTwoSidesDoNotKnowEachOther(String side, String other) {
    Pattern forbidden = Pattern.compile(OURS + "adapters\\." + other + "\\..*");

    assertEquals(
        List.of(), namesUsedIn("adapters/" + side, name -> forbidden.matcher(name).matches()));
  }

  private static List<String> namesUsedIn(String layer, Predicate<String> rejected) {
    List<Path> files = sources().filter(file -> isIn(layer, file)).toList();
    assertFalse(files.isEmpty(), "no classes found in " + layer);
    return files.stream()
        .flatMap(
            file -> namesIn(file).filter(rejected).map(name -> file.getFileName() + ": " + name))
        .toList();
  }

  private static Stream<String> namesIn(Path file) {
    String code = read(file).replaceFirst("package .*;", "");
    return QUALIFIED_NAME.matcher(code).results().map(MatchResult::group);
  }

  private static boolean isIn(String layer, Path file) {
    return pathInPackage(file).matches(MODULE + layer + "/.*");
  }

  private static boolean isStray(String path) {
    return !path.matches(KNOWN_LAYER);
  }

  private static String pathInPackage(Path file) {
    return file.toString().replace('\\', '/').replaceFirst(".*/src/main/java/", "");
  }

  private static Stream<Path> sources() {
    try (Stream<Path> files = Files.walk(BACKEND)) {
      return files.filter(HexagonalStructureTest::isMainClass).toList().stream();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static boolean isMainClass(Path file) {
    return file.toString().replace('\\', '/').matches(".*/src/main/java/.*\\.java");
  }

  private static String read(Path file) {
    try {
      return Files.readString(file);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
