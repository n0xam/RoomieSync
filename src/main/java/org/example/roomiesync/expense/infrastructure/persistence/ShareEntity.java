package org.example.roomiesync.expense.infrastructure.persistence;

import jakarta.persistence.*;

@Entity
@Table(name = "shares")
public class ShareEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  public long householdId;
  public long expenseId;
  public long memberId;
  public long cents;

  public ShareEntity() {}
}
