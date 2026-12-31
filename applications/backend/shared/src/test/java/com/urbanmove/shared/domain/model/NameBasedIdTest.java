package com.urbanmove.shared.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class NameBasedIdTest {

  @Test
  void itIsTheVersion5IdThatAnyOtherToolCalculates() {
    assertEquals(
        "fcde3c85-2270-590f-9e7c-ee003d65e0e2", NameBasedId.of("http://www.example.com/"));
  }

  @Test
  void theSameNameAlwaysGivesTheSameId() {
    assertEquals(NameBasedId.of("a"), NameBasedId.of("a"));
    assertNotEquals(NameBasedId.of("a"), NameBasedId.of("b"));
    assertEquals(5, UUID.fromString(NameBasedId.of("a")).version());
  }
}
