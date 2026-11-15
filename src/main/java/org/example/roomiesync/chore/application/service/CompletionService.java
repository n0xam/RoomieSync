package org.example.roomiesync.chore.application.service;

import java.time.*;
import java.util.*;
import org.example.roomiesync.absence.application.port.AbsenceDirectory;
import org.example.roomiesync.chore.application.dto.*;
import org.example.roomiesync.chore.application.port.*;
import org.example.roomiesync.chore.domain.model.*;
import org.example.roomiesync.household.application.port.MemberDirectory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CompletionService {
  private final TaskStore tasks;
  private final MemberDirectory households;
  private final AbsenceDirectory absences;
  private final Clock clock;
  private final ChoreQueries queries;

  public CompletionService(
      TaskStore tasks,
      MemberDirectory households,
      AbsenceDirectory absences,
      Clock clock,
      ChoreQueries queries) {
    this.tasks = tasks;
    this.households = households;
    this.absences = absences;
    this.clock = clock;
    this.queries = queries;
  }

  public void deleteTask(long g, long id) {
    requireTask(g, id);
    tasks.delete(id);
  }

  private Task requireTask(long g, long id) {
    return queries.tasks(g).stream()
        .filter(t -> t.id() == id)
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Paskyrimas nerastas"));
  }

  public void editTask(
      long g, long id, Long member, LocalDate due, int points, LocalDate completed) {
    var t = requireTask(g, id);
    var plan =
        queries.plans(g).stream().filter(p -> p.id() == t.planId()).findFirst().orElseThrow();
    if (due == null
        || due.isBefore(plan.week())
        || due.isAfter(plan.endDate())
        || points <= 0
        || points > 10000) throw new IllegalArgumentException("Netinkama darbo data arba taškai");
    if (member != null) {
      var m = households.member(g, member);
      if (m.archived() && !Objects.equals(member, t.memberId()))
        throw new IllegalArgumentException("Archyvuotam nariui naujo darbo skirti negalima");
      if (absences.away(g, member, due))
        throw new IllegalArgumentException("Narys darbo dieną išvykęs");
    }
    if (completed != null
        && (member == null
            || completed.isAfter(LocalDate.now(clock))
            || completed.isBefore(plan.week())
            || absences.away(g, member, completed)))
      throw new IllegalArgumentException("Netinkama atlikimo data");
    tasks.save(
        new Task(
            id,
            g,
            t.planId(),
            t.choreId(),
            t.title(),
            points,
            due,
            member,
            completed,
            member == null ? "Nepriskirta" : ""));
  }

  public void complete(long g, long id, LocalDate date) {
    var t =
        queries.tasks(g).stream()
            .filter(v -> v.id() == id)
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Darbas nerastas"));
    if (t.completedDate() != null) return;
    if (t.memberId() == null) throw new IllegalArgumentException("Darbas neturi atsakingo nario");
    if (date == null
        || date.isAfter(LocalDate.now(clock))
        || date.isBefore(
            queries.plans(g).stream()
                .filter(p -> p.id() == t.planId())
                .findFirst()
                .orElseThrow()
                .week())
        || absences.away(g, t.memberId(), date))
      throw new IllegalArgumentException("Netinkama atlikimo data arba narys išvykęs");
    tasks.save(
        new Task(
            t.id(),
            g,
            t.planId(),
            t.choreId(),
            t.title(),
            t.points(),
            t.dueDate(),
            t.memberId(),
            date,
            t.reason()));
  }
}
