package org.example.roomiesync.household.infrastructure.persistence;

import jakarta.persistence.*;

@Entity
@Table(name = "members")
public class MemberEntity {
  public boolean archived;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  public long householdId;
  public String name;

  public MemberEntity() {}
}
