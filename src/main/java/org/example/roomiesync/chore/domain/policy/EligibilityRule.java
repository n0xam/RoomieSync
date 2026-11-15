package org.example.roomiesync.chore.domain.policy;

import org.example.roomiesync.chore.domain.model.RotationData.*;

/** Pure predicate: false excludes this member-work edge. Implementations must not mutate input. */
public interface EligibilityRule {
  boolean allows(Member member, Work work, Input input);
}
