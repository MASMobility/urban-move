package com.urbanmove.shared.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class RunNameTest {

  private static final Instant START = Instant.parse("2026-12-13T10:00:00.120Z");

  @Test
  void theStartOfARunIsReadBackFromThePathOfItsFiles() {
    String path = "curated/events/day=2026-12-13/" + RunName.of(START) + "/domain=rides/file";

    assertEquals("run=20261213T100000.120Z", RunName.of(START));
    assertEquals(START, RunName.startOf(path));
  }

  @Test
  void aFileOutsideARunIsAnError() {
    assertThrows(
        IllegalArgumentException.class, () -> RunName.startOf("curated/events/notes.txt"));
  }
}
