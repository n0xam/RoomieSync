package org.example.roomiesync.chore.application.service;

import java.time.*;
import java.util.*;
import org.example.roomiesync.chore.application.dto.*;
import org.example.roomiesync.chore.application.port.*;
import org.example.roomiesync.chore.domain.model.*;
import org.springframework.stereotype.Service;

/** Stable entry point for chore use cases; transaction boundaries belong to the delegates. */
@Service
public class ChoreService {
  private final ChoreQueries choreQueries;
  private final ChoreCatalogService choreCatalogService;
  private final PlanningService planningService;
  private final CompletionService completionService;

  public ChoreService(
      ChoreQueries choreQueries,
      ChoreCatalogService choreCatalogService,
      PlanningService planningService,
      CompletionService completionService) {
    this.choreQueries = choreQueries;
    this.choreCatalogService = choreCatalogService;
    this.planningService = planningService;
    this.completionService = completionService;
  }

  public void editChore(long g, long id, String title, int points) {
    choreCatalogService.editChore(g, id, title, points);
  }

  public void deleteChore(long g, long id) {
    choreCatalogService.deleteChore(g, id);
  }

  public void deletePlan(long g, long id) {
    planningService.deletePlan(g, id);
  }

  public void deleteTask(long g, long id) {
    completionService.deleteTask(g, id);
  }

  public void editTask(
      long g, long id, Long member, LocalDate due, int points, LocalDate completed) {
    completionService.editTask(g, id, member, due, points, completed);
  }

  public List<Chore> chores(long g) {
    return choreQueries.chores(g);
  }

  public List<Task> tasks(long g) {
    return choreQueries.tasks(g);
  }

  public List<WeekPlan> plans(long g) {
    return choreQueries.plans(g);
  }

  public void add(long g, String title, int points) {
    choreCatalogService.add(g, title, points);
  }

  public List<RequestedWork> expand(LocalDate start, LocalDate end, List<RepeatedWork> selected) {
    return planningService.expand(start, end, selected);
  }

  public WeekPlan generate(long g, LocalDate start, List<RequestedWork> requested) {
    return planningService.generate(g, start, requested);
  }

  public WeekPlan generate(long g, LocalDate start, LocalDate end, List<RequestedWork> requested) {
    return planningService.generate(g, start, end, requested);
  }


  public List<Task> preview(long g, LocalDate start, LocalDate end, List<RequestedWork> requested) {
    return planningService.preview(g, start, end, requested);
  }

  public void complete(long g, long id, LocalDate date) {
    completionService.complete(g, id, date);
  }
}
