package org.example.roomiesync.chore.domain.policy;

import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import org.example.roomiesync.chore.domain.model.AssignmentGraph.*;
import org.example.roomiesync.chore.domain.model.RotationData.*;

/**
 * Weighted, indivisible assignment on the eligibility graph. Return priorities are reserved
 * chronologically; remaining work is placed heaviest first. This deterministic heuristic balances
 * load without claiming a global optimum.
 */
public final class BalancedGraphRotation implements ChoreAssignmentPolicy {
  private final AssignmentGraphBuilder graphBuilder;

  public BalancedGraphRotation(AssignmentGraphBuilder graphBuilder) {
    this.graphBuilder = graphBuilder;
  }

  public List<Assignment> assign(Input input) {
    var graph = graphBuilder.build(input);
    Map<Long, Long> planned = new HashMap<>();
    Map<Long, LocalDate> last = new HashMap<>();
    for (var h : input.history())
      if (h.assigned().isBefore(input.week()))
        last.merge(h.memberId(), h.assigned(), (a, b) -> a.isAfter(b) ? a : b);
    Map<Long, Assignment> assigned = new HashMap<>();
    Set<Absence> consumed = new HashSet<>();
    // Do not grant an already consumed return priority again in a later, separate plan.
    for (var absence : input.absences()) {
      var returned = absence.end().plusDays(1);
      var until = returned.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
      if (input.history().stream()
          .anyMatch(
              h ->
                  h.memberId() == absence.memberId()
                      && !h.assigned().isBefore(returned)
                      && !h.assigned().isAfter(until))) consumed.add(absence);
    }
    var chronological =
        graph.stream()
            .sorted(
                Comparator.comparing((Node n) -> n.work().date())
                    .thenComparingLong(n -> n.work().id()))
            .toList();
    for (var node : chronological) {
      var priority =
          node.edges().stream()
              .filter(
                  e ->
                      input.absences().stream()
                          .anyMatch(
                              a -> eligibleReturn(a, e.memberId(), node.work().date(), consumed)))
              .toList();
      if (!priority.isEmpty()) {
        long member = choose(priority, planned, last).memberId();
        place(node, member, assigned, planned, last);
        consumed.addAll(
            input.absences().stream()
                .filter(a -> eligibleReturn(a, member, node.work().date(), consumed))
                .toList());
      }
    }
    var heaviest =
        graph.stream()
            .sorted(
                Comparator.comparingInt((Node n) -> n.work().points())
                    .reversed()
                    .thenComparingInt(n -> n.edges().size())
                    .thenComparing(n -> n.work().date())
                    .thenComparingLong(n -> n.work().id()))
            .toList();
    for (var node : heaviest) {
      if (assigned.containsKey(node.work().id())) continue;
      if (node.edges().isEmpty())
        assigned.put(
            node.work().id(),
            new Assignment(node.work().id(), null, "Nėra tinkamų pasiekiamų narių darbui atlikti"));
      else place(node, choose(node.edges(), planned, last).memberId(), assigned, planned, last);
    }
    return chronological.stream().map(n -> assigned.get(n.work().id())).toList();
  }

  private boolean eligibleReturn(Absence a, long member, LocalDate date, Set<Absence> consumed) {
    LocalDate returned = a.end().plusDays(1);
    return a.memberId() == member
        && !consumed.contains(a)
        && !date.isBefore(returned)
        && !date.isAfter(returned.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)));
  }

  private Edge choose(List<Edge> edges, Map<Long, Long> planned, Map<Long, LocalDate> last) {
    return edges.stream()
        .min(
            Comparator.comparingLong(
                    (Edge e) -> e.historicalPoints() + planned.getOrDefault(e.memberId(), 0L))
                .thenComparing(e -> last.getOrDefault(e.memberId(), LocalDate.MIN))
                .thenComparingLong(Edge::memberId))
        .orElseThrow();
  }

  private void place(
      Node node,
      long member,
      Map<Long, Assignment> assigned,
      Map<Long, Long> planned,
      Map<Long, LocalDate> last) {
    assigned.put(node.work().id(), new Assignment(node.work().id(), member, ""));
    planned.merge(member, (long) node.work().points(), Long::sum);
    last.merge(member, node.work().date(), (a, b) -> a.isAfter(b) ? a : b);
  }
}
