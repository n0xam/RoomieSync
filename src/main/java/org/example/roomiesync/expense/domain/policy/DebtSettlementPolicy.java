package org.example.roomiesync.expense.domain.policy;

import java.util.*;
import org.example.roomiesync.expense.domain.model.Payment;

public interface DebtSettlementPolicy {
  /**
   * Requires balances summing to zero. Returns positive non-self payments that clear every balance,
   * without mutating input. Rejects a non-zero sum.
   */
  List<Payment> settle(Map<Long, Long> balances);
}
