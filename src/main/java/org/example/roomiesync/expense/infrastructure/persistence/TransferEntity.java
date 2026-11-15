package org.example.roomiesync.expense.infrastructure.persistence;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "transfers")
public class TransferEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  public long householdId;
  public long fromId;
  public long toId;
  public LocalDate date;
  public long cents;
  public String requestKey;

  public TransferEntity() {}
}
