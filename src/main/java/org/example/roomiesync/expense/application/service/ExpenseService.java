package org.example.roomiesync.expense.application.service;

import java.time.*;
import java.util.*;
import org.example.roomiesync.expense.application.port.*;
import org.example.roomiesync.expense.domain.model.*;
import org.example.roomiesync.expense.domain.policy.*;
import org.springframework.stereotype.Service;

/** Stable entry point for finance use cases; transaction boundaries belong to the delegates. */
@Service
public class ExpenseService {
  private final ExpenseQueries expenseQueries;
  private final ExpenseEntryService expenseEntryService;
  private final SettlementService settlementService;
  private final TransferService transferService;

  public ExpenseService(
      ExpenseQueries expenseQueries,
      ExpenseEntryService expenseEntryService,
      SettlementService settlementService,
      TransferService transferService) {
    this.expenseQueries = expenseQueries;
    this.expenseEntryService = expenseEntryService;
    this.settlementService = settlementService;
    this.transferService = transferService;
  }

  public Expense expense(long g, long id) {
    return expenseQueries.expense(g, id);
  }

  public Transfer transfer(long g, long id) {
    return expenseQueries.transfer(g, id);
  }

  public List<Long> participants(long g, long id) {
    return expenseQueries.participants(g, id);
  }

  public void editExpense(
      long g,
      long id,
      long payer,
      String description,
      LocalDate date,
      long cents,
      List<Long> participants) {
    expenseEntryService.editExpense(g, id, payer, description, date, cents, participants);
  }

  public void deleteExpense(long g, long id) {
    expenseEntryService.deleteExpense(g, id);
  }

  public void editTransfer(long g, long id, long from, long to, long cents, LocalDate date) {
    transferService.editTransfer(g, id, from, to, cents, date);
  }

  public void deleteTransfer(long g, long id) {
    transferService.deleteTransfer(g, id);
  }

  public List<Expense> expenses(long g) {
    return expenseQueries.expenses(g);
  }

  public List<Transfer> transfers(long g) {
    return expenseQueries.transfers(g);
  }

  public Map<Long, Long> balances(long g) {
    return settlementService.balances(g);
  }

  public List<Payment> payments(long g) {
    return settlementService.payments(g);
  }

  public void add(
      long g,
      long payer,
      String description,
      LocalDate date,
      long cents,
      List<Long> participants,
      String key) {
    expenseEntryService.add(g, payer, description, date, cents, participants, key);
  }

  public void pay(long g, long from, long to, long cents, String key) {
    transferService.pay(g, from, to, cents, key);
  }
}
