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
public class TransferService {
  private final TransferStore transfers;
  private final MemberDirectory households;
  private final Clock clock;
  private final ExpenseQueries queries;
  private final SettlementService settlements;

  public TransferService(
      TransferStore transfers,
      MemberDirectory households,
      Clock clock,
      ExpenseQueries queries,
      SettlementService settlements) {
    this.transfers = transfers;
    this.households = households;
    this.clock = clock;
    this.queries = queries;
    this.settlements = settlements;
  }

  public void editTransfer(long g, long id, long from, long to, long cents, LocalDate date) {
    var old = queries.transfer(g, id);
    households.member(g, from);
    households.member(g, to);
    validateDate(date);
    new Payment(from, to, cents);
    transfers.save(new Transfer(id, g, from, to, date, cents, old.requestKey()));
  }

  public void deleteTransfer(long g, long id) {
    queries.transfer(g, id);
    transfers.delete(id);
  }

  public void pay(long g, long from, long to, long cents, String key) {
    households.member(g, from);
    households.member(g, to);
    validateKey(key);
    if (queries.transfers(g).stream().anyMatch(t -> t.requestKey().equals(key))) return;
    var payment = new Payment(from, to, cents);
    if (!settlements.payments(g).contains(payment))
      throw new IllegalArgumentException("Mokėjimų planas pasikeitė. Atnaujinkite puslapį.");
    transfers.save(new Transfer(0, g, from, to, LocalDate.now(clock), cents, key));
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
