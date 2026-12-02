package org.example.roomiesync.chore.application.service;

import java.time.*;
import java.util.*;
import org.example.roomiesync.absence.application.port.AbsenceDirectory;
import org.example.roomiesync.chore.application.dto.*;
import org.example.roomiesync.chore.application.port.*;
import org.example.roomiesync.chore.domain.model.*;
import org.example.roomiesync.chore.domain.policy.ChoreAssignmentPolicy;
import org.example.roomiesync.chore.domain.policy.OccurrenceDates;
import org.example.roomiesync.household.application.port.MemberDirectory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PlanningService {
  private final WeekPlanStore plans;
  private final TaskStore tasks;
  private final MemberDirectory households;
  private final AbsenceDirectory absences;
  private final ChoreAssignmentPolicy policy;
  private final ChoreQueries queries;

  public PlanningService(
      WeekPlanStore plans,
      TaskStore tasks,
      MemberDirectory households,
      AbsenceDirectory absences,
      ChoreAssignmentPolicy policy,
      ChoreQueries queries) {
    this.plans = plans;
    this.tasks = tasks;
    this.households = households;
    this.absences = absences;
    this.policy = policy;
    this.queries = queries;
  }

  public List<RequestedWork> expand(LocalDate start, LocalDate end, List<RepeatedWork> selected) {
    validatePeriod(start, end);
    if (selected.isEmpty()) throw new IllegalArgumentException("Pasirinkite bent vieną darbą");
    var result = new ArrayList<RequestedWork>();
    Set<Long> ids = new HashSet<>();
    for (var choice :
        selected.stream().sorted(Comparator.comparingLong(RepeatedWork::choreId)).toList()) {
      if (!ids.add(choice.choreId()))
        throw new IllegalArgumentException("Darbas pasirinktas kelis kartus");
      for (var date : OccurrenceDates.distribute(start, end, choice.count()))
        result.add(new RequestedWork(choice.choreId(), date));
    }
    if (result.size() > 1000)
      throw new IllegalArgumentException("Viename plane gali būti iki 1000 atlikimų");
    return List.copyOf(result);
  }

  private void validatePeriod(LocalDate start, LocalDate end) {
    if (start == null
        || end == null
        || end.isBefore(start)
        || java.time.temporal.ChronoUnit.DAYS.between(start, end) > 365)
      throw new IllegalArgumentException("Pasirinkite laikotarpį nuo 1 iki 366 dienų");
  }

  public WeekPlan generate(long g, LocalDate start, List<RequestedWork> requested) {
    return generate(g, start, start.plusDays(6), requested);
  }

  public WeekPlan generate(long g, LocalDate start, LocalDate end, List<RequestedWork> requested) {
    households.lockGroup(g);
    validatePeriod(start, end);
    var existing =
        queries.plans(g).stream()
            .filter(p -> p.week().equals(start) && p.endDate().equals(end))
            .findFirst();
    if (existing.isPresent()) return existing.get();
    var draft = preview(g, start, end, requested);
    var plan = plans.save(new WeekPlan(0, g, start, end));
    for (var t : draft)
      tasks.save(
          new Task(
              0,
              g,
              plan.id(),
              t.choreId(),
              t.title(),
              t.points(),
              t.dueDate(),
              t.memberId(),
              null,
              t.reason()));
    return plan;
  }


  public List<Task> preview(long g, LocalDate start, LocalDate end, List<RequestedWork> requested) {
    households.lockGroup(g);
    validatePeriod(start, end);
    if (queries.plans(g).stream()
        .anyMatch(p -> !p.endDate().isBefore(start) && !p.week().isAfter(end)))
      throw new IllegalArgumentException(
          "Šiam laikotarpiui jau yra planas. Pasirinkite nesikertančias datas arba pašalinkite seną"
              + " planą.");
    if (requested.isEmpty() || requested.size() > 1000)
      throw new IllegalArgumentException("Pasirinkite nuo 1 iki 1000 atlikimų");
    if (requested.stream().anyMatch(r -> r.date() == null))
      throw new IllegalArgumentException("Nurodykite darbo datą");
    var ordered =
        requested.stream()
            .sorted(Comparator.comparing(RequestedWork::choreId).thenComparing(RequestedWork::date))
            .toList();
    Map<Long, Chore> definitions = new HashMap<>();
    queries.chores(g).forEach(c -> definitions.put(c.id(), c));
    var works = new ArrayList<RotationData.Work>();
    var occurrenceChores = new HashMap<Long, Chore>();
    var occurrenceDates = new HashMap<Long, LocalDate>();
    for (int i = 0; i < ordered.size(); i++) {
      var r = ordered.get(i);
      if (r.date() == null || r.date().isBefore(start) || r.date().isAfter(end))
        throw new IllegalArgumentException("Darbo data turi patekti į laikotarpį");
      var c = definitions.get(r.choreId());
      if (c == null) throw new IllegalArgumentException("Darbas nerastas");
      works.add(new RotationData.Work(i, r.date(), c.points()));
      occurrenceChores.put((long) i, c);
      occurrenceDates.put((long) i, r.date());
    }
    var members =
        households.members(g).stream()
            .filter(m -> !m.archived())
            .map(m -> new RotationData.Member(m.id()))
            .toList();
    var away =
        absences.list(g).stream()
            .map(a -> new RotationData.Absence(a.memberId(), a.startDate(), a.endDate()))
            .toList();
    var history =
        new ArrayList<>(
            queries.tasks(g).stream()
                .filter(t -> t.memberId() != null)
                .map(
                    t ->
                        new RotationData.History(
                            t.memberId(), t.dueDate(), t.completedDate(), t.points()))
                .toList());
    List<Task> result = new ArrayList<>();
    var assignments =
        policy.assign(
            new RotationData.Input(
                start,
                members,
                away,
                works,
                history,
                households.heavyWorkThreshold(g)));
    for (var a : assignments) {
      var c = occurrenceChores.get(a.workId());
      var date = occurrenceDates.get(a.workId());
      result.add(
          new Task(0, g, 0, c.id(), c.title(), c.points(), date, a.memberId(), null, a.reason()));
    }
    return List.copyOf(result);
  }

  public void deletePlan(long g, long id) {
    if (queries.plans(g).stream().noneMatch(p -> p.id() == id))
      throw new IllegalArgumentException("Planas nerastas");
    queries.tasks(g).stream().filter(t -> t.planId() == id).forEach(t -> tasks.delete(t.id()));
    plans.delete(id);
  }
}
