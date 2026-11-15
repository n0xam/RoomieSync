package org.example.roomiesync.expense.domain.policy;

import java.util.*;

/**
 * Returns nonnegative shares for distinct participants, summing exactly to cents. Rejects a
 * nonpositive amount or empty participants. Does not mutate the input list.
 */
public interface ExpenseSplitPolicy {
  Map<Long, Long> split(long cents, List<Long> participants);
}
