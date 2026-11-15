package org.example.roomiesync.chore.domain.policy;

import org.example.roomiesync.chore.domain.model.RotationData.*;

public final class AvailabilityRule implements EligibilityRule {
  public boolean allows(Member member, Work work, Input input) {
    return input.absences().stream()
        .noneMatch(
            a ->
                a.memberId() == member.id()
                    && !work.date().isBefore(a.start())
                    && !work.date().isAfter(a.end()));
  }
}
