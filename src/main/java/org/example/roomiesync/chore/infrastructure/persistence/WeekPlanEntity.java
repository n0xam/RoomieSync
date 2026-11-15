package org.example.roomiesync.chore.infrastructure.persistence;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "week_plans")
public class WeekPlanEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  public long householdId;
  public LocalDate week;
  public LocalDate endDate;

  public WeekPlanEntity() {}
}
