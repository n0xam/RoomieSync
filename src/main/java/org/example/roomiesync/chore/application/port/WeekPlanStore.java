package org.example.roomiesync.chore.application.port;

import java.util.*;
import org.example.roomiesync.chore.domain.model.WeekPlan;

public interface WeekPlanStore {
  WeekPlan save(WeekPlan value);

  Optional<WeekPlan> find(long id);

  List<WeekPlan> inHousehold(long householdId);

  void delete(long id);
}
