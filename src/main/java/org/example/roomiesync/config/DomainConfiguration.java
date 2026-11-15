package org.example.roomiesync.config;

import java.time.*;
import org.example.roomiesync.chore.domain.policy.*;
import org.example.roomiesync.expense.domain.policy.*;
import org.springframework.context.annotation.*;

@Configuration
public class DomainConfiguration {
  @Bean
  Clock clock() {
    return Clock.system(ZoneId.of("Europe/Vilnius"));
  }

  @Bean
  ChoreAssignmentPolicy rotation(AssignmentGraphBuilder graphBuilder) {
    return new BalancedGraphRotation(graphBuilder);
  }

  @Bean
  EligibilityRule availabilityRule() {
    return new AvailabilityRule();
  }

  @Bean
  EligibilityRule immunityRule() {
    return new HeavyWorkImmunityRule();
  }

  @Bean
  AssignmentGraphBuilder graphBuilder(java.util.List<EligibilityRule> rules) {
    return new WorkAssignmentGraph(rules);
  }

  @Bean
  BalanceCalculator balances() {
    return new BalanceCalculator();
  }

  @Bean
  ExpenseSplitPolicy expenseSplit() {
    return new EqualExpenseSplit();
  }

  @Bean
  DebtSettlementPolicy debts() {
    return new GreedySettlement();
  }
}
