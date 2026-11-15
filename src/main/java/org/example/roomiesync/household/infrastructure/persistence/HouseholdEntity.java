package org.example.roomiesync.household.infrastructure.persistence;

import jakarta.persistence.*;

@Entity
@Table(name = "households")
public class HouseholdEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  public String name;

  public HouseholdEntity() {}
}
