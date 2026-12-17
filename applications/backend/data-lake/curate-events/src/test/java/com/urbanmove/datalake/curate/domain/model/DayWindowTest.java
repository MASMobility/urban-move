package com.urbanmove.datalake.curate.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class DayWindowTest {

  private static final LocalDate FIRST = LocalDate.of(2026, 12, 31);

  @Test
  void bothDaysAreIncluded() {
    LocalDate last = FIRST.plusDays(1);

    assertEquals(List.of(FIRST, last), new DayWindow(FIRST, last).days());
  }

  @Test
  void aWindowCanBeCountedBackFromItsLastDay() {
    assertEquals(new DayWindow(FIRST, FIRST.plusDays(6)), DayWindow.endingOn(FIRST.plusDays(6), 7));
  }

  @Test
  void aWindowHasBetweenOneAndThirtyOneDays() {
    assertEquals(31, new DayWindow(FIRST, FIRST.plusDays(30)).days().size());
    assertThrows(IllegalArgumentException.class, () -> new DayWindow(FIRST, FIRST.plusDays(31)));
    assertThrows(IllegalArgumentException.class, () -> new DayWindow(FIRST, FIRST.minusDays(1)));
  }
}
