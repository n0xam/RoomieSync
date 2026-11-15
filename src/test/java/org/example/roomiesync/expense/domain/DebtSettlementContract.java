package org.example.roomiesync.expense.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.example.roomiesync.expense.domain.policy.DebtSettlementPolicy;
import org.junit.jupiter.api.Test;

/** Checks observable guarantees independently of the chosen settlement algorithm. */
interface DebtSettlementContract {
  DebtSettlementPolicy settlementPolicy();

  @Test
  default void clearsBalancesWithoutChangingInput() {
    var balances = new LinkedHashMap<>(Map.of(1L, -1750L, 2L, 1250L, 3L, 500L, 4L, 0L));
    var original = Map.copyOf(balances);
    var remaining = new HashMap<>(balances);
    for (var payment : settlementPolicy().settle(balances)) {
      assertTrue(payment.cents() > 0);
      assertNotEquals(payment.from(), payment.to());
      assertTrue(balances.containsKey(payment.from()));
      assertTrue(balances.containsKey(payment.to()));
      remaining.merge(payment.from(), payment.cents(), Long::sum);
      remaining.merge(payment.to(), -payment.cents(), Long::sum);
    }
    assertTrue(remaining.values().stream().allMatch(value -> value == 0));
    assertEquals(original, balances);
    assertTrue(settlementPolicy().settle(Map.of()).isEmpty());
    assertTrue(settlementPolicy().settle(Map.of(1L, 0L)).isEmpty());
  }

  @Test
  default void rejectsUnbalancedInput() {
    assertThrows(
        IllegalArgumentException.class,
        () -> settlementPolicy().settle(Map.of(1L, 100L, 2L, -99L)));
  }
}
