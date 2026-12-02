package org.example.roomiesync.expense.web;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import org.example.roomiesync.expense.application.service.ExpenseService;
import org.example.roomiesync.household.application.port.MemberDirectory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/groups/{g}/expenses")
public class ExpenseEditor {
  private final ExpenseService service;
  private final MemberDirectory households;
  private final Clock clock;

  public ExpenseEditor(ExpenseService service, MemberDirectory households, Clock clock) {
    this.service = service;
    this.households = households;
    this.clock = clock;
  }

  private void model(long g, Model m) {
    m.addAttribute("group", households.lockGroup(g));
    m.addAttribute("members", households.members(g));
    m.addAttribute("nicknames", households.nicknames(g));
    m.addAttribute("today", LocalDate.now(clock));
  }

  @GetMapping("/{id}/edit")
  String edit(@PathVariable long g, @PathVariable long id, Model m) {
    model(g, m);
    var item = service.expense(g, id);
    m.addAttribute("item", item);
    m.addAttribute("amount", BigDecimal.valueOf(item.cents(), 2).toPlainString());
    m.addAttribute("participants", service.participants(g, id));
    return "expense/edit";
  }

  @PostMapping("/{id}/edit")
  String save(
      @PathVariable long g,
      @PathVariable long id,
      @RequestParam long payer,
      @RequestParam String description,
      @RequestParam LocalDate date,
      @RequestParam BigDecimal amount,
      @RequestParam(required = false) List<Long> participants) {
    service.editExpense(
        g,
        id,
        payer,
        description,
        date,
        cents(amount),
        participants == null ? List.of() : participants);
    return back(g);
  }

  @PostMapping("/{id}/delete")
  String delete(@PathVariable long g, @PathVariable long id) {
    service.deleteExpense(g, id);
    return back(g);
  }

  @GetMapping("/transfers/{id}/edit")
  String transfer(@PathVariable long g, @PathVariable long id, Model m) {
    model(g, m);
    var item = service.transfer(g, id);
    m.addAttribute("item", item);
    m.addAttribute("amount", BigDecimal.valueOf(item.cents(), 2).toPlainString());
    return "expense/transfer-edit";
  }

  @PostMapping("/transfers/{id}/edit")
  String saveTransfer(
      @PathVariable long g,
      @PathVariable long id,
      @RequestParam long from,
      @RequestParam long to,
      @RequestParam BigDecimal amount,
      @RequestParam LocalDate date) {
    service.editTransfer(g, id, from, to, cents(amount), date);
    return back(g);
  }

  @PostMapping("/transfers/{id}/delete")
  String deleteTransfer(@PathVariable long g, @PathVariable long id) {
    service.deleteTransfer(g, id);
    return back(g);
  }

  private long cents(BigDecimal amount) {
    try {
      return amount.movePointRight(2).longValueExact();
    } catch (ArithmeticException e) {
      throw new IllegalArgumentException(
          "Įveskite sumą ne daugiau nei dviejų skaitmenų po kablelio tikslumu");
    }
  }

  private String back(long g) {
    return "redirect:/groups/" + g + "/expenses";
  }
}
