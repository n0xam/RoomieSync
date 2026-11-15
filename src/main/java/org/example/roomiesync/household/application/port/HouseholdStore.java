package org.example.roomiesync.household.application.port;

import java.util.*;
import org.example.roomiesync.household.domain.model.Household;

public interface HouseholdStore {
  Household save(Household value);

  /** Plain lookup without an exclusive row lock; empty for an unknown ID. */
  Optional<Household> find(long id);

  /**
   * Requires a transaction. An existing row is exclusively locked until transaction completion.
   * Returns empty for an unknown ID. Implementations must preserve these semantics.
   */
  Optional<Household> findForUpdate(long id);

  List<Household> all();

  void deleteWithContents(long id);
}
