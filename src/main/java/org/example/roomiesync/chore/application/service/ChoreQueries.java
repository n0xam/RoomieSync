package org.example.roomiesync.chore.application.service;

import java.time.*;
import java.util.*;
import org.example.roomiesync.chore.application.dto.*;
import org.example.roomiesync.chore.application.port.*;
import org.example.roomiesync.chore.domain.model.*;
import org.example.roomiesync.household.application.port.MemberDirectory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ChoreQueries {
  private final ChoreStore chores;
  private final TaskStore tasks;
  private final WeekPlanStore plans;
  private final MemberDirectory households;

  public ChoreQueries(
      ChoreStore chores, TaskStore tasks, WeekPlanStore plans, MemberDirectory households) {
    this.chores = chores;
    this.tasks = tasks;
    this.plans = plans;
    this.households = households;
  }

  public List<Chore> chores(long g) {
    households.lockGroup(g);
    return chores.inHousehold(g);
  }

  public List<Task> tasks(long g) {
    households.lockGroup(g);
    return tasks.inHousehold(g);
  }

  public List<WeekPlan> plans(long g) {
    households.lockGroup(g);
    return plans.inHousehold(g);
  }
}
