package com.urbanmove.shared.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class DeterministicIdTest {

  @Test
  void theSameKeyAlwaysGivesTheSameVersion5Id() {
    assertEquals(
        "3e17d662-7516-5462-bc4a-275f78503991",
        DeterministicId.of("vehicle-1/2026-12-31T10:00:00Z"));
  }

  @Test
  void anotherKeyGivesAnotherId() {
    assertNotEquals(DeterministicId.of("vehicle-1"), DeterministicId.of("vehicle-2"));
  }
}
