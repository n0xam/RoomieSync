package org.example.roomiesync.config;

import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import org.example.roomiesync.absence.application.service.AbsenceService;
import org.example.roomiesync.account.application.port.AccountStore;
import org.example.roomiesync.account.application.service.AccountService;
import org.example.roomiesync.account.domain.model.AccountEmail;
import org.example.roomiesync.chore.application.dto.RequestedWork;
import org.example.roomiesync.chore.application.service.ChoreService;
import org.example.roomiesync.expense.application.service.ExpenseService;
import org.example.roomiesync.household.application.service.HouseholdService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("demo")
public class DemoData implements CommandLineRunner {
  private final HouseholdService groups;
  private final AbsenceService absences;
  private final ChoreService chores;
  private final ExpenseService expenses;
  private final Clock clock;
  private final AccountService accounts;
  private final AccountStore accountStore;
  private final String demoEmail;
  private final String demoPassword;

  public DemoData(
      HouseholdService groups,
      AbsenceService absences,
      ChoreService chores,
      ExpenseService expenses,
      Clock clock,
      AccountService accounts,
      AccountStore accountStore,
      @Value("${roomiesync.demo.email:demo@roomiesync.local}") String demoEmail,
      @Value("${roomiesync.demo.password:roomiesync-demo-password}") String demoPassword) {
    this.groups = groups;
    this.absences = absences;
    this.chores = chores;
    this.expenses = expenses;
    this.clock = clock;
    this.accounts = accounts;
    this.accountStore = accountStore;
    this.demoEmail = demoEmail;
    this.demoPassword = demoPassword;
  }

  @Override
  @Transactional
  @org.jspecify.annotations.NullMarked
  public void run(String... args) {
    if (accountStore.byEmail(AccountEmail.normalize(demoEmail)).isEmpty()) {
      accounts.register(demoEmail, "RoomieSync demo", demoPassword);
    }
    var previous = SecurityContextHolder.getContext();
    var demoContext = SecurityContextHolder.createEmptyContext();
    demoContext.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(
            AccountEmail.normalize(demoEmail),
            "demo",
            List.of(new SimpleGrantedAuthority("USER"))));
    SecurityContextHolder.setContext(demoContext);
    try {
      if (groups.groups().stream().anyMatch(g -> g.name().equals("Demo · Saulėtekio butas"))) return;
      long g = groups.create("Demo · Saulėtekio butas").id();
      long a = groups.members(g).getFirst().id();
      groups.rename(g, a, "A · Austėja");
      long b = groups.add(g, "B · Benas").id(),
          c = groups.add(g, "C · Cezaris").id();
      LocalDate today = LocalDate.now(clock),
          week = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
      chores.add(g, "Virtuvės valymas", 5);
      chores.add(g, "Vonios generalinis valymas", 20);
      chores.add(g, "Šiukšlių išnešimas", 3);
      var definitions = chores.chores(g);
      var prior =
          chores.generate(
              g,
              week.minusWeeks(1),
              List.of(new RequestedWork(definitions.get(1).id(), week.minusWeeks(1))));
      chores.tasks(g).stream()
          .filter(t -> t.planId() == prior.id())
          .forEach(t -> chores.complete(g, t.id(), week.minusDays(2)));
      absences.add(g, c, week.plusWeeks(1), week.plusWeeks(1).plusDays(6));
      expenses.add(
          g,
          a,
          "Bendri pirkiniai",
          today,
          3000,
          List.of(a, b, c),
          "00000000-0000-0000-0000-000000000001");
      expenses.add(
          g,
          b,
          "Pirkinys Austėjai",
          today,
          1000,
          List.of(a),
          "00000000-0000-0000-0000-000000000002");
    } finally {
      SecurityContextHolder.setContext(previous);
    }
  }
}
