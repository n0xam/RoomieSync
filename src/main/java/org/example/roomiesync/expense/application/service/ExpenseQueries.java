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
public class ExpenseQueries {
  private final ExpenseStore expenses;
  private final ShareStore shares;
  private final TransferStore transfers;
  private final MemberDirectory households;

  public ExpenseQueries(
      ExpenseStore expenses,
      ShareStore shares,
      TransferStore transfers,
      MemberDirectory households) {
    this.expenses = expenses;
    this.shares = shares;
    this.transfers = transfers;
    this.households = households;
  }

  public Expense expense(long g, long id) {
    return expenses(g).stream()
        .filter(e -> e.id() == id)
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Išlaida nerasta"));
  }

  public Transfer transfer(long g, long id) {
    return transfers(g).stream()
        .filter(t -> t.id() == id)
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Pervedimas nerastas"));
  }

  public List<Long> participants(long g, long id) {
    expense(g, id);
    return shares.inHousehold(g).stream()
        .filter(s -> s.expenseId() == id)
        .map(Share::memberId)
        .toList();
  }

  public List<Expense> expenses(long g) {
    households.lockGroup(g);
    return expenses.inHousehold(g);
  }

  public List<Transfer> transfers(long g) {
    households.lockGroup(g);
    return transfers.inHousehold(g);
  }
}
