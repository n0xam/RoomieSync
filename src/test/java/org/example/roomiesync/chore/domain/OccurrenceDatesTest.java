package org.example.roomiesync.chore.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;
import org.example.roomiesync.chore.domain.policy.OccurrenceDates;
import org.junit.jupiter.api.Test;

class OccurrenceDatesTest {
  @Test
  void evenlySpreadsInclusiveDates() {
    var start = LocalDate.of(2026, 11, 18);
    assertEquals(
        List.of(start, start.plusDays(5), start.plusDays(10)),
        OccurrenceDates.distribute(start, start.plusDays(10), 3));
    assertEquals(List.of(start), OccurrenceDates.distribute(start, start.plusDays(10), 1));
    assertEquals(List.of(start), OccurrenceDates.distribute(start, start, 1));
    assertEquals(
        List.of(start, start.plusDays(1), start.plusDays(2)),
        OccurrenceDates.distribute(start, start.plusDays(2), 3));
  }

  @Test
  void rejectsInvalidCountsAndPeriods() {
    var day = LocalDate.of(2026, 11, 18);
    assertThrows(IllegalArgumentException.class, () -> OccurrenceDates.distribute(day, day, 0));
    assertThrows(IllegalArgumentException.class, () -> OccurrenceDates.distribute(day, day, 2));
    assertThrows(
        IllegalArgumentException.class, () -> OccurrenceDates.distribute(day, day.minusDays(1), 1));
    assertThrows(IllegalArgumentException.class, () -> OccurrenceDates.distribute(null, day, 1));
    assertThrows(IllegalArgumentException.class, () -> OccurrenceDates.distribute(day, null, 1));
  }
}
