package org.example.roomiesync.absence.infrastructure.persistence;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "absences")
public class AbsenceEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  public long householdId;
  public long memberId;
  public LocalDate startDate;
  public LocalDate endDate;

  public AbsenceEntity() {}
}
