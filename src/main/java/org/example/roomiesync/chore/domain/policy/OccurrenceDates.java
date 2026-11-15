package org.example.roomiesync.chore.domain.policy;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Spreads occurrences across inclusive calendar dates; one occurrence uses the first day. */
public final class OccurrenceDates {
  private OccurrenceDates() {}

  public static List<LocalDate> distribute(LocalDate start, LocalDate end, int count) {
    if (start == null || end == null || end.isBefore(start))
      throw new IllegalArgumentException("Netinkamas laikotarpis");
    long span = ChronoUnit.DAYS.between(start, end);
    if (count < 1 || count > span + 1)
      throw new IllegalArgumentException(
          "Atlikimų skaičius turi būti bent 1 ir neviršyti laikotarpio dienų skaičiaus");
    List<LocalDate> dates = new ArrayList<>();
    for (int i = 0; i < count; i++)
      dates.add(start.plusDays(count == 1 ? 0 : i * span / (count - 1)));
    return List.copyOf(dates);
  }
}
