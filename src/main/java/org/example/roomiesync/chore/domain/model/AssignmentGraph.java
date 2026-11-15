package org.example.roomiesync.chore.domain.model;

import java.util.List;

/** Framework-independent immutable graph data shared by builders and assignment strategies. */
public final class AssignmentGraph {
  private AssignmentGraph() {}

  public record Edge(long memberId, long historicalPoints) {}

  public record Node(RotationData.Work work, List<Edge> edges) {
    public Node {
      edges = List.copyOf(edges);
    }
  }
}
