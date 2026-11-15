package org.example.roomiesync.expense.application.service;

import java.time.*;
import java.util.*;
import org.example.roomiesync.expense.application.port.*;
import org.example.roomiesync.expense.domain.model.*;
import org.example.roomiesync.expense.domain.policy.*;
import org.example.roomiesync.household.application.port.MemberDirectory;
import org.example.roomiesync.shared.domain.TextValidation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ExpenseEntryService {
  private final ExpenseStore expenses;
  private final ShareStore shares;
  private final MemberDirectory households;
  private final ExpenseSplitPolicy splitPolicy;
  private final Clock clock;
  private final ExpenseQueries queries;

  public ExpenseEntryService(
      ExpenseStore expenses,
      ShareStore shares,
      MemberDirectory households,
      ExpenseSplitPolicy splitPolicy,
      Clock clock,
      ExpenseQueries queries) {
    this.expenses = expenses;
    this.shares = shares;
    this.households = households;
    this.splitPolicy = splitPolicy;
    this.clock = clock;
    this.queries = queries;
  }

  public void editExpense(
      long g,
      long id,
      long payer,
      String description,
      LocalDate date,
      long cents,
      List<Long> participants) {
    var old = queries.expense(g, id);
    households.member(g, payer);
    validateDate(date);
    participants.forEach(m -> households.member(g, m));
    var split = splitPolicy.split(cents, participants);
    var title = TextValidation.required(description);
    shares.inHousehold(g).stream()
        .filter(s -> s.expenseId() == id)
        .forEach(s -> shares.delete(s.id()));
    expenses.save(new Expense(id, g, payer, title, date, cents, old.requestKey()));
    split.forEach((member, amount) -> shares.save(new Share(0, g, id, member, amount)));
  }

  public void deleteExpense(long g, long id) {
    queries.expense(g, id);
    shares.inHousehold(g).stream()
        .filter(s -> s.expenseId() == id)
        .forEach(s -> shares.delete(s.id()));
    expenses.delete(id);
  }

  public void add(
      long g,
      long payer,
      String description,
      LocalDate date,
      long cents,
      List<Long> participants,
      String key) {
    households.member(g, payer);
    validateKey(key);
    if (queries.expenses(g).stream().anyMatch(e -> e.requestKey().equals(key))) return;
    if (date == null || date.isAfter(LocalDate.now(clock)))
      throw new IllegalArgumentException("Netinkama išlaidų data");
    participants.forEach(id -> households.member(g, id));
    var split = splitPolicy.split(cents, participants);
    var expense =
        expenses.save(
            new Expense(0, g, payer, TextValidation.required(description), date, cents, key));
    split.forEach((id, amount) -> shares.save(new Share(0, g, expense.id(), id, amount)));
  }

  private void validateDate(LocalDate date) {
    if (date == null || date.isAfter(LocalDate.now(clock)))
      throw new IllegalArgumentException("Netinkama data");
  }

  private void validateKey(String key) {
    try {
      UUID.fromString(key);
    } catch (Exception e) {
      throw new IllegalArgumentException("Netinkamas užklausos identifikatorius");
    }
  }
}
