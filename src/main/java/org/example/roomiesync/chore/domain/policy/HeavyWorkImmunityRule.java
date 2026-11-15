package org.example.roomiesync.chore.domain.policy;

import java.time.*;
import java.time.temporal.TemporalAdjusters;
import org.example.roomiesync.chore.domain.model.RotationData.*;

public final class HeavyWorkImmunityRule implements EligibilityRule {
  public boolean allows(Member member, Work work, Input input) {
    var week = work.date().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    return work.points() <= 15
        || input.history().stream()
            .noneMatch(
                h ->
                    h.memberId() == member.id()
                        && h.completed() != null
                        && h.points() > 15
                        && !h.completed().isBefore(week.minusWeeks(1))
                        && h.completed().isBefore(week));
  }
}
