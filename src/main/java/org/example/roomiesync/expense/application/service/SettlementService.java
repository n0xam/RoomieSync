package org.example.roomiesync.expense.application.service;

import java.time.*;
import java.util.*;
import org.example.roomiesync.expense.application.port.*;
import org.example.roomiesync.expense.domain.model.*;
import org.example.roomiesync.expense.domain.policy.*;
import org.example.roomiesync.household.application.port.MemberDirectory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SettlementService {
  private final ShareStore shares;
  private final MemberDirectory households;
  private final BalanceCalculator calculator;
  private final DebtSettlementPolicy policy;
  private final ExpenseQueries queries;

  public SettlementService(
      ShareStore shares,
      MemberDirectory households,
      BalanceCalculator calculator,
      DebtSettlementPolicy policy,
      ExpenseQueries queries) {
    this.shares = shares;
    this.households = households;
    this.calculator = calculator;
    this.policy = policy;
    this.queries = queries;
  }

  public Map<Long, Long> balances(long g) {
    households.lockGroup(g);
    var parts = shares.inHousehold(g);
    return calculator.calculate(
        households.members(g).stream()
            .map(org.example.roomiesync.household.domain.model.Member::id)
            .toList(),
        queries.expenses(g).stream()
            .map(
                e -> {
                  Map<Long, Long> split = new TreeMap<>();
                  parts.stream()
                      .filter(s -> s.expenseId() == e.id())
                      .forEach(s -> split.put(s.memberId(), s.cents()));
                  return new BalanceCalculator.Expense(e.payerId(), split);
                })
            .toList(),
        queries.transfers(g).stream()
            .map(t -> new Payment(t.fromId(), t.toId(), t.cents()))
            .toList());
  }

  public List<Payment> payments(long g) {
    return policy.settle(balances(g));
  }
}
