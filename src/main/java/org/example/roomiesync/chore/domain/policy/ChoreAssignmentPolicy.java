package org.example.roomiesync.chore.domain.policy;

import java.util.List;
import org.example.roomiesync.chore.domain.model.RotationData.*;

public interface ChoreAssignmentPolicy {
  /**
   * Returns one assignment per valid unique work ID in chronological/ID order. A null member marks
   * an impossible assignment and must include a reason. Must not mutate input, award completion
   * points or assign unavailable/immune members.
   */
  List<Assignment> assign(Input input);
}
