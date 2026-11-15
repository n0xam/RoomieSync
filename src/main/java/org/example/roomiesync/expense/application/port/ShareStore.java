package org.example.roomiesync.expense.application.port;

import java.util.*;
import org.example.roomiesync.expense.domain.model.Share;

public interface ShareStore {
  Share save(Share value);

  Optional<Share> find(long id);

  List<Share> inHousehold(long householdId);

  void delete(long id);
}
