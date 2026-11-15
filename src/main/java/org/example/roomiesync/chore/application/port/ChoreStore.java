package org.example.roomiesync.chore.application.port;

import java.util.*;
import org.example.roomiesync.chore.domain.model.Chore;

public interface ChoreStore {
  Chore save(Chore value);

  Optional<Chore> find(long id);

  List<Chore> inHousehold(long householdId);

  void delete(long id);
}
