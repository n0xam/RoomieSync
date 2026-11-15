package org.example.roomiesync.expense.domain;

import org.example.roomiesync.expense.domain.policy.*;

class GreedySettlementTest implements DebtSettlementContract {
  public DebtSettlementPolicy settlementPolicy() {
    return new GreedySettlement();
  }
}
