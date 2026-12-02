package org.example.roomiesync.chore.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.time.*;
import java.util.*;
import org.example.roomiesync.chore.domain.model.AssignmentGraph.Edge;
import org.example.roomiesync.chore.domain.model.AssignmentGraph.Node;
import org.example.roomiesync.chore.domain.model.RotationData.*;
import org.example.roomiesync.chore.domain.policy.*;
import org.junit.jupiter.api.Test;

class BalancedGraphRotationTest {
  @Test
  void additionalEligibilityRuleComposesWithExistingRules() {
    EligibilityRule onlyThirdMember = (member, work, input) -> member.id() == 3;
    var work = new Work(1, week, 5);
    var input = new Input(week, members, List.of(), List.of(work), List.of());
    var existingRules =
        new WorkAssignmentGraph(List.of(new AvailabilityRule(), new HeavyWorkImmunityRule()));
    assertEquals(
        1L,
        new BalancedGraphRotation(existingRules).assign(input).getFirst().memberId(),
        "Existing policy selects the lowest-id member when all candidates are eligible");

    var graph =
        new WorkAssignmentGraph(
            List.of(new AvailabilityRule(), new HeavyWorkImmunityRule(), onlyThirdMember));
    assertEquals(3L, new BalancedGraphRotation(graph).assign(input).getFirst().memberId());
    var absent =
        new Input(week, members, List.of(new Absence(3, week, week)), input.works(), List.of());
    var result = new BalancedGraphRotation(graph).assign(absent).getFirst();
    assertNull(result.memberId());
    assertFalse(result.reason().isBlank());
  }

  @Test
  void assignmentUsesInjectedGraphBuilder() {
    var work = new Work(1, week, 5);
    var input = new Input(week, members, List.of(), List.of(work), List.of());
    AssignmentGraphBuilder builder =
        supplied -> {
          assertSame(input, supplied);
          return List.of(new Node(work, List.of(new Edge(2, 0))));
        };
    assertEquals(2L, new BalancedGraphRotation(builder).assign(input).getFirst().memberId());
  }

  @Test
  void screenshotIsBalancedAcrossCalendarWeeks() {
    var start = LocalDate.of(2026, 11, 14);
    var works =
        List.of(
            new Work(1, start, 15),
            new Work(2, start, 5),
            new Work(3, start, 10),
            new Work(4, start, 5),
            new Work(5, start.plusDays(6), 15));
    var input = new Input(start, members, List.of(), works, List.of());
    var result = policy.assign(input);
    Map<Long, Integer> totals = new TreeMap<>();
    for (var a : result)
      totals.merge(
          a.memberId(),
          works.stream().filter(w -> w.id() == a.workId()).findFirst().orElseThrow().points(),
          Integer::sum);
    assertEquals(List.of(15, 15, 20), totals.values().stream().sorted().toList());
    var reversed = new ArrayList<>(works);
    Collections.reverse(reversed);
    assertEquals(
        result,
        policy.assign(new Input(start, members.reversed(), List.of(), reversed, List.of())));
  }

  @Test
  void eligibilityGraphHasOnlyAllowedEdges() {
    var graph =
        new WorkAssignmentGraph(List.of(new AvailabilityRule(), new HeavyWorkImmunityRule()))
            .build(
                new Input(
                    week,
                    members,
                    List.of(new Absence(1, week, week.plusDays(6))),
                    List.of(new Work(1, week, 20), new Work(2, week.plusWeeks(1), 20)),
                    List.of(history(2, 20, 2))));
    assertEquals(List.of(3L), graph.getFirst().edges().stream().map(Edge::memberId).toList());
    assertEquals(
        List.of(1L, 2L, 3L), graph.getLast().edges().stream().map(Edge::memberId).toList());
  }

  @Test
  void consumedReturnPriorityIsNotReusedAndLaterReturnCanBeUsed() {
    var absence = new Absence(1, week.minusDays(3), week.minusDays(1));
    var history = List.of(new History(1, week, null, 5), history(1, 30, 14));
    assertEquals(
        2L,
        assign(List.of(absence), history, new Work(1, week.plusDays(1), 5)).getFirst().memberId());
    assertEquals(
        1L,
        assign(
                List.of(new Absence(1, week.plusDays(1), week.plusDays(6))),
                List.of(history(1, 30, 14)),
                new Work(1, week.plusDays(7), 5))
            .getFirst()
            .memberId());
  }

  @Test
  void duplicateWorkIdsAreRejected() {
    assertThrows(
        IllegalArgumentException.class,
        () -> assign(List.of(), List.of(), new Work(1, week, 5), new Work(1, week, 10)));
  }

  final LocalDate week = LocalDate.of(2026, 11, 9);
  final List<Member> members = List.of(new Member(1), new Member(2), new Member(3));
  final BalancedGraphRotation policy =
      new BalancedGraphRotation(
          new WorkAssignmentGraph(List.of(new AvailabilityRule(), new HeavyWorkImmunityRule())));

  History history(long id, int points, int days) {
    return new History(id, week.minusDays(days), week.minusDays(days), points);
  }

  List<Assignment> assign(List<Absence> absences, List<History> history, Work... works) {
    return policy.assign(new Input(week, members, absences, List.of(works), history));
  }

  @Test
  void absentLowestMemberIsSkipped() {
    assertEquals(
        2L,
        assign(
                List.of(new Absence(1, week, week.plusDays(6))),
                List.of(history(1, 4, 7), history(2, 8, 7), history(3, 12, 7)),
                new Work(1, week, 5))
            .getFirst()
            .memberId());
  }

  @Test
  void tiesUseOldestAssignmentThenId() {
    assertEquals(
        1L,
        assign(
                List.of(),
                List.of(history(1, 8, 14), history(2, 8, 7), history(3, 12, 7)),
                new Work(1, week, 5))
            .getFirst()
            .memberId());
    assertEquals(1L, assign(List.of(), List.of(), new Work(1, week, 5)).getFirst().memberId());
  }

  @Test
  void returnDoesNotOverrideImmunityAndSurvivesUntilLightWork() {
    var result =
        assign(
            List.of(new Absence(1, week.minusDays(3), week.minusDays(1))),
            List.of(history(1, 20, 7), history(1, 4, 14), history(2, 6, 7), history(3, 9, 7)),
            new Work(1, week, 20),
            new Work(2, week.plusDays(1), 5),
            new Work(3, week.plusDays(2), 5));
    assertEquals(List.of(2L, 1L, 3L), result.stream().map(Assignment::memberId).toList());
  }

  @Test
  void nobodyAvailable() {
    var abs = members.stream().map(m -> new Absence(m.id(), week, week.plusDays(6))).toList();
    var result = assign(abs, List.of(), new Work(1, week, 5));
    assertNull(result.getFirst().memberId());
    assertFalse(result.getFirst().reason().isBlank());
  }

  @Test
  void fourWeekWindowAndCompletionOnly() {
    var history =
        List.of(
            history(1, 100, 29),
            history(2, 4, 28),
            new History(3, week.minusDays(2), null, 100),
            new History(1, week, week, 100));
    assertEquals(1L, assign(List.of(), history, new Work(1, week, 5)).getFirst().memberId());
  }

  @Test
  void fifteenIsLightSixteenIsHeavy() {
    var history = List.of(history(1, 16, 7), history(2, 30, 14), history(3, 40, 14));
    assertEquals(1L, assign(List.of(), history, new Work(1, week, 15)).getFirst().memberId());
    assertEquals(2L, assign(List.of(), history, new Work(1, week, 16)).getFirst().memberId());
  }

  @Test
  void householdHeavyWorkThresholdControlsImmunityAndReturnPriority() {
    var absence = new Absence(1, week.minusDays(3), week.minusDays(1));
    var previousHeavyWork = new History(1, week.minusDays(7), week.minusDays(7), 18);
    var work = new Work(1, week, 16);
    var defaultThreshold =
        new Input(week, List.of(new Member(1), new Member(2)), List.of(absence), List.of(work),
            List.of(previousHeavyWork));
    var customThreshold =
        new Input(
            week,
            List.of(new Member(1), new Member(2)),
            List.of(absence),
            List.of(work),
            List.of(previousHeavyWork),
            20);

    assertEquals(2L, policy.assign(defaultThreshold).getFirst().memberId());
    assertEquals(1L, policy.assign(customThreshold).getFirst().memberId());
  }

  @Test
  void plannedLoadIsCountedWithoutChangingEarnedPoints() {
    var result =
        assign(
            List.of(),
            List.of(history(2, 5, 7), history(3, 10, 7)),
            new Work(2, week, 20),
            new Work(1, week, 5));
    assertEquals(List.of(2L, 1L), result.stream().map(Assignment::memberId).toList());
    assertEquals(1, result.getFirst().workId());
  }

  @Test
  void absenceBoundsAndPriorityExpiry() {
    assertEquals(
        2L,
        assign(List.of(new Absence(1, week, week)), List.of(), new Work(1, week, 5))
            .getFirst()
            .memberId());
    assertEquals(
        2L,
        assign(
                List.of(new Absence(1, week.minusDays(4), week.minusDays(2))),
                List.of(history(1, 10, 14)),
                new Work(1, week, 5))
            .getFirst()
            .memberId());
  }

  @Test
  void invalidDatesAndPoints() {
    assertThrows(
        IllegalArgumentException.class,
        () -> assign(List.of(), List.of(), new Work(1, week.minusDays(1), 1)));
    assertThrows(
        IllegalArgumentException.class, () -> assign(List.of(), List.of(), new Work(1, null, 1)));
    assertThrows(
        IllegalArgumentException.class, () -> assign(List.of(), List.of(), new Work(1, week, 0)));
  }
}
