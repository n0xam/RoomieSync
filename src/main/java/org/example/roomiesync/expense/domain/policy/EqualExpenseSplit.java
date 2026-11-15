package org.example.roomiesync.expense.domain.policy;

import java.util.*;

public final class EqualExpenseSplit implements ExpenseSplitPolicy {
  public Map<Long, Long> split(long cents, List<Long> members) {
    var ids = members.stream().distinct().sorted().toList();
    if (cents <= 0 || ids.isEmpty())
      throw new IllegalArgumentException("Nurodykite sumą ir dalyvius");
    Map<Long, Long> shares = new LinkedHashMap<>();
    for (int i = 0; i < ids.size(); i++)
      shares.put(ids.get(i), cents / ids.size() + (i < cents % ids.size() ? 1 : 0));
    return shares;
  }
}
