package org.example.roomiesync.expense.domain.policy;

import java.util.*;
import org.example.roomiesync.expense.domain.model.Payment;

public final class GreedySettlement implements DebtSettlementPolicy {
  public List<Payment> settle(Map<Long, Long> balances) {
    if (balances.values().stream().reduce(0L, Math::addExact) != 0)
      throw new IllegalArgumentException("Balansų suma nėra nulis");
    var left = new TreeMap<>(balances);
    List<Payment> result = new ArrayList<>();
    while (true) {
      var debtor =
          left.entrySet().stream()
              .filter(e -> e.getValue() < 0)
              .min(
                  Comparator.<Map.Entry<Long, Long>>comparingLong(Map.Entry::getValue)
                      .thenComparingLong(Map.Entry::getKey));
      if (debtor.isEmpty()) return List.copyOf(result);
      var creditor =
          left.entrySet().stream()
              .filter(e -> e.getValue() > 0)
              .min(
                  Comparator.<Map.Entry<Long, Long>>comparingLong(Map.Entry::getValue)
                      .reversed()
                      .thenComparingLong(Map.Entry::getKey))
              .orElseThrow();
      long from = debtor.get().getKey(),
          to = creditor.getKey(),
          amount = Math.min(-left.get(from), left.get(to));
      result.add(new Payment(from, to, amount));
      left.put(from, left.get(from) + amount);
      left.put(to, left.get(to) - amount);
    }
  }
}
