package org.example.roomiesync.expense.web;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.example.roomiesync.expense.application.service.ExpenseService;
import org.example.roomiesync.household.application.port.MemberDirectory;
import org.springframework.stereotype.Controller;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/groups/{g}/expenses")
public class ExpenseController {
  private final ExpenseService service;
  private final MemberDirectory households;
  private final Clock clock;

  public ExpenseController(ExpenseService service, MemberDirectory households, Clock clock) {
    this.service = service;
    this.households = households;
    this.clock = clock;
  }

  @GetMapping
  String list(@PathVariable long g, Model m) {
    m.addAttribute("group", households.lockGroup(g));
    m.addAttribute("members", households.members(g));
    m.addAttribute("nicknames", households.nicknames(g));
    m.addAttribute("expenses", service.expenses(g));
    m.addAttribute("transfers", service.transfers(g));
    m.addAttribute("balances", service.balances(g));
    var payments = service.payments(g);
    m.addAttribute(
        "payments",
        payments.stream()
            .map(
                payment ->
                    new org.example.roomiesync.expense.application.dto.PaymentForm(
                        payment.from(),
                        payment.to(),
                        payment.cents(),
                        UUID.randomUUID().toString()))
            .toList());
    m.addAttribute("requestKey", UUID.randomUUID().toString());
    m.addAttribute("today", LocalDate.now(clock));
    return "expense/list";
  }

  @PostMapping
  RedirectView add(
      @PathVariable long g,
      @RequestParam long payer,
      @RequestParam String description,
      @RequestParam LocalDate date,
      @RequestParam BigDecimal amount,
      @RequestParam(required = false) List<Long> participants,
      @RequestParam String requestKey) {
    long cents;
    try {
      cents = amount.movePointRight(2).longValueExact();
    } catch (ArithmeticException e) {
      throw new IllegalArgumentException(
          "Suma turi turėti ne daugiau kaip du skaitmenis po kablelio");
    }
    service.add(
        g,
        payer,
        description,
        date,
        cents,
        participants == null ? List.of() : participants,
        requestKey);
    return new RedirectView("/groups/" + g + "/expenses");
  }

  @PostMapping("/pay")
  RedirectView pay(
      @PathVariable long g,
      @RequestParam long from,
      @RequestParam long to,
      @RequestParam long cents,
      @RequestParam String requestKey) {
    service.pay(g, from, to, cents, requestKey);
    return new RedirectView("/groups/" + g + "/expenses");
  }
}
