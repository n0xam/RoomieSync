package org.example.roomiesync.chore.domain.model;

import java.time.LocalDate;
import java.util.List;

public final class RotationData {
  private RotationData() {}

  public record Member(long id) {}

  public record Absence(long memberId, LocalDate start, LocalDate end) {}

  public record Work(long id, LocalDate date, int points) {}

  public record History(long memberId, LocalDate assigned, LocalDate completed, int points) {}

  public record Assignment(long workId, Long memberId, String reason) {}

  public static final int DEFAULT_HEAVY_WORK_THRESHOLD = 15;

  public record Input(
      LocalDate week,
      List<Member> members,
      List<Absence> absences,
      List<Work> works,
      List<History> history,
      int heavyWorkThreshold) {
    public Input(
        LocalDate week,
        List<Member> members,
        List<Absence> absences,
        List<Work> works,
        List<History> history) {
      this(week, members, absences, works, history, DEFAULT_HEAVY_WORK_THRESHOLD);
    }

    public Input {
      if (heavyWorkThreshold < 1 || heavyWorkThreshold > 10000)
        throw new IllegalArgumentException("Netinkama sunkaus darbo taškų riba");
    }
  }
}
