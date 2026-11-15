package org.example.roomiesync.expense.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.example.roomiesync.expense.domain.policy.ExpenseSplitPolicy;
import org.junit.jupiter.api.Test;

/** Implement this contract when adding another split policy. */
interface ExpenseSplitContract {
  ExpenseSplitPolicy splitPolicy();

  @Test
  default void preservesEveryCentAndDoesNotChangeParticipants() {
    var participants = new ArrayList<>(List.of(3L, 1L, 2L, 1L));
    var original = List.copyOf(participants);
    for (long cents : new long[] {1, 2, 100, 10001}) {
      var shares = splitPolicy().split(cents, participants);
      assertEquals(Set.of(1L, 2L, 3L), shares.keySet());
      assertEquals(cents, shares.values().stream().mapToLong(Long::longValue).sum());
      assertTrue(shares.values().stream().allMatch(value -> value >= 0));
      assertEquals(original, participants);
    }
  }

  @Test
  default void rejectsInvalidSplitRequests() {
    assertThrows(IllegalArgumentException.class, () -> splitPolicy().split(0, List.of(1L)));
    assertThrows(IllegalArgumentException.class, () -> splitPolicy().split(-1, List.of(1L)));
    assertThrows(IllegalArgumentException.class, () -> splitPolicy().split(100, List.of()));
  }
}
