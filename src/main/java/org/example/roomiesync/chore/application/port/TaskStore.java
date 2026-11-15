package org.example.roomiesync.chore.application.port;

import java.util.*;
import org.example.roomiesync.chore.domain.model.Task;

public interface TaskStore {
  Task save(Task value);

  Optional<Task> find(long id);

  List<Task> inHousehold(long householdId);

  void delete(long id);
}
