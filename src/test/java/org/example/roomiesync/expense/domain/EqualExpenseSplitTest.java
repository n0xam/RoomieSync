package org.example.roomiesync.expense.domain;

import org.example.roomiesync.expense.domain.policy.*;

class EqualExpenseSplitTest implements ExpenseSplitContract {
  public ExpenseSplitPolicy splitPolicy() {
    return new EqualExpenseSplit();
  }
}
