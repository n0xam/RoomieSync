package org.example.roomiesync.absence.application.port;

import java.util.*;
import org.example.roomiesync.absence.domain.model.Absence;

public interface AbsenceStore {
  Absence save(Absence value);

  Optional<Absence> find(long id);

  List<Absence> inHousehold(long householdId);

  void delete(long id);
}
