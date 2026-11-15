package org.example.roomiesync.expense.domain.policy;

import java.util.*;
import org.example.roomiesync.expense.domain.model.Payment;

public final class BalanceCalculator {
  public record Expense(long payer, Map<Long, Long> shares) {}

  public Map<Long, Long> calculate(
      List<Long> members, List<Expense> expenses, List<Payment> payments) {
    Map<Long, Long> balance = new TreeMap<>();
    members.forEach(id -> balance.put(id, 0L));
    for (var e : expenses)
      for (var s : e.shares().entrySet()) {
        if (s.getValue() < 0) throw new IllegalArgumentException("Neigiama dalis");
        add(balance, e.payer(), s.getValue());
        add(balance, s.getKey(), -s.getValue());
      }
    for (var p : payments) {
      add(balance, p.from(), p.cents());
      add(balance, p.to(), -p.cents());
    }
    return Collections.unmodifiableMap(balance);
  }

  private void add(Map<Long, Long> balances, long id, long delta) {
    if (!balances.containsKey(id)) throw new IllegalArgumentException("Nežinomas narys");
    balances.put(id, Math.addExact(balances.get(id), delta));
  }
}
