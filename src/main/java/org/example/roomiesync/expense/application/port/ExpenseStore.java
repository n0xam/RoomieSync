package org.example.roomiesync.expense.application.port;

import java.util.*;
import org.example.roomiesync.expense.domain.model.Expense;

public interface ExpenseStore {
  Expense save(Expense value);

  Optional<Expense> find(long id);

  List<Expense> inHousehold(long householdId);

  void delete(long id);
}
