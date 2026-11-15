package org.example.roomiesync.household.domain.model;

public record Member(long id, long householdId, String name, boolean archived) {
  public Member(long id, long householdId, String name) {
    this(id, householdId, name, false);
  }
}
