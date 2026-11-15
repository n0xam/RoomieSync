package org.example.roomiesync.expense.infrastructure.persistence;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "expenses")
public class ExpenseEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  public long householdId;
  public long payerId;
  public String description;
  public LocalDate date;
  public long cents;
  public String requestKey;

  public ExpenseEntity() {}
}
