package org.example.roomiesync.chore.domain.policy;

import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import org.example.roomiesync.chore.domain.model.AssignmentGraph.*;
import org.example.roomiesync.chore.domain.model.RotationData.*;

/** Bipartite adjacency list: work vertices connect only to eligible member vertices. */
public final class WorkAssignmentGraph implements AssignmentGraphBuilder {
  private final List<EligibilityRule> rules;

  public WorkAssignmentGraph(List<EligibilityRule> rules) {
    this.rules = List.copyOf(rules);
  }

  public List<Node> build(Input input) {
    List<Node> graph = new ArrayList<>();
    Set<Long> ids = new HashSet<>();
    for (var work : input.works()) {
      if (work.date() == null
          || work.date().isBefore(input.week())
          || work.points() <= 0
          || !ids.add(work.id()))
        throw new IllegalArgumentException("Netinkamas arba pasikartojantis darbas");
      LocalDate week = work.date().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
      List<Edge> edges = new ArrayList<>();
      for (var member :
          input.members().stream().sorted(Comparator.comparingLong(Member::id)).toList()) {
        if (rules.stream().anyMatch(rule -> !rule.allows(member, work, input))) continue;
        long points =
            input.history().stream()
                .filter(
                    h ->
                        h.memberId() == member.id()
                            && h.completed() != null
                            && !h.completed().isBefore(week.minusWeeks(4))
                            && h.completed().isBefore(week))
                .mapToLong(History::points)
                .sum();
        edges.add(new Edge(member.id(), points));
      }
      graph.add(new Node(work, List.copyOf(edges)));
    }
    return List.copyOf(graph);
  }
}
