package org.example.roomiesync.expense.application.port;

import java.util.*;
import org.example.roomiesync.expense.domain.model.Transfer;

public interface TransferStore {
  Transfer save(Transfer value);

  Optional<Transfer> find(long id);

  List<Transfer> inHousehold(long householdId);

  void delete(long id);
}
