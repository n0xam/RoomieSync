package org.example.roomiesync.chore.domain.policy;

import java.util.List;
import org.example.roomiesync.chore.domain.model.AssignmentGraph.Node;
import org.example.roomiesync.chore.domain.model.RotationData.Input;

/** Returns one node per unique work occurrence; edges reference only eligible input members. */
public interface AssignmentGraphBuilder {
  List<Node> build(Input input);
}
