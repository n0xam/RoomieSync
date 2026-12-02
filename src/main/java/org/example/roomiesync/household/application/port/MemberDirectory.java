package org.example.roomiesync.household.application.port;

import java.util.List;
import java.util.Map;
import org.example.roomiesync.household.domain.model.*;

/** Group-scoped membership access. Missing groups or foreign members are rejected. */
public interface MemberDirectory {
  /** Locks the group until the calling transaction completes, or rejects a missing group. */
  Household lockGroup(long id);

  /** Rejects a caller without an active membership in this household. */
  void requireAdmin(long id);

  List<Member> members(long group);

  Member member(long group, long id);

  int heavyWorkThreshold(long group);

  Map<Long, String> nicknames(long group);
}
