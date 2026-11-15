package org.example.roomiesync.household.application.port;

import java.util.*;
import org.example.roomiesync.household.domain.model.Member;

public interface MemberStore {
  Member save(Member value);

  Optional<Member> find(long id);

  List<Member> inHousehold(long householdId);
}
