package org.example.roomiesync.expense.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.example.roomiesync.expense.domain.model.Payment;
import org.example.roomiesync.expense.domain.policy.*;
import org.junit.jupiter.api.Test;

class FinanceTest {
  final BalanceCalculator calculator = new BalanceCalculator();
  final ExpenseSplitPolicy splitPolicy = new EqualExpenseSplit();
  final GreedySettlement policy = new GreedySettlement();

  @Test
  void readmeExampleAndSettlement() {
    var balances =
        calculator.calculate(
            List.of(1L, 2L, 3L),
            List.of(
                new BalanceCalculator.Expense(1, splitPolicy.split(3000, List.of(1L, 2L, 3L))),
                new BalanceCalculator.Expense(2, Map.of(1L, 1000L))),
            List.of());
    assertEquals(Map.of(1L, 1000L, 2L, 0L, 3L, -1000L), balances);
    assertEquals(List.of(new Payment(3, 1, 1000)), policy.settle(balances));
  }

  @Test
  void unequalChain() {
    assertEquals(
        List.of(new Payment(1, 2, 1000), new Payment(1, 3, 1000)),
        policy.settle(Map.of(1L, -2000L, 2L, 1000L, 3L, 1000L)));
  }

  @Test
  void exactCentSplit() {
    assertEquals(
        Map.of(1L, 334L, 2L, 333L, 3L, 333L), splitPolicy.split(1000, List.of(3L, 2L, 1L, 1L)));
  }

  @Test
  void paidTransfersClearDebt() {
    var balances =
        calculator.calculate(
            List.of(1L, 2L),
            List.of(new BalanceCalculator.Expense(1, Map.of(2L, 500L))),
            List.of(new Payment(2, 1, 500)));
    assertEquals(Map.of(1L, 0L, 2L, 0L), balances);
    assertTrue(policy.settle(balances).isEmpty());
  }

  @Test
  void preservesBalancesForTwoToTenMembers() {
    var random = new Random(42);
    for (int n = 2; n <= 10; n++)
      for (int sample = 0; sample < 30; sample++) {
        Map<Long, Long> balances = new TreeMap<>();
        long sum = 0;
        for (long id = 1; id < n; id++) {
          long v = random.nextInt(10001) - 5000;
          balances.put(id, v);
          sum += v;
        }
        balances.put((long) n, -sum);
        var payments = policy.settle(balances);
        var cleared = new TreeMap<>(balances);
        for (var p : payments) {
          cleared.merge(p.from(), p.cents(), Long::sum);
          cleared.merge(p.to(), -p.cents(), Long::sum);
        }
        assertTrue(cleared.values().stream().allMatch(v -> v == 0));
        assertTrue(payments.size() <= n - 1);
      }
  }

  @Test
  void invalidInputs() {
    assertThrows(IllegalArgumentException.class, () -> splitPolicy.split(0, List.of(1L)));
    assertThrows(IllegalArgumentException.class, () -> splitPolicy.split(1, List.of()));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            calculator.calculate(
                List.of(1L), List.of(new BalanceCalculator.Expense(2, Map.of(1L, 1L))), List.of()));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            calculator.calculate(
                List.of(1L),
                List.of(new BalanceCalculator.Expense(1, Map.of(1L, -1L))),
                List.of()));
    assertThrows(IllegalArgumentException.class, () -> policy.settle(Map.of(1L, 1L)));
    assertThrows(IllegalArgumentException.class, () -> new Payment(1, 1, 1));
    assertThrows(IllegalArgumentException.class, () -> new Payment(1, 2, 0));
  }
}
