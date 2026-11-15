package org.example.roomiesync.chore.infrastructure.persistence;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "tasks")
public class TaskEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  public long householdId;
  public long planId;
  public long choreId;
  public String title;
  public int points;
  public LocalDate dueDate;
  public Long memberId;
  public LocalDate completedDate;
  public String reason;

  public TaskEntity() {}
}
