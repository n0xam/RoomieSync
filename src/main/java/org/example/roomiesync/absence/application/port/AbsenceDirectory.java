package org.example.roomiesync.absence.application.port;

import java.time.LocalDate;
import java.util.List;
import org.example.roomiesync.absence.domain.model.Absence;

public interface AbsenceDirectory {
  List<Absence> list(long group);

  boolean away(long group, long member, LocalDate date);
}
