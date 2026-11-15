package org.example.roomiesync.chore.infrastructure.persistence;

import jakarta.persistence.*;

@Entity
@Table(name = "chores")
public class ChoreEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  public long householdId;
  public String title;
  public int points;

  public ChoreEntity() {}
}
