package org.example.roomiesync.account.domain.model;

public record Account(long id, String email, String displayName, String passwordHash) {
  @Override
  public String toString() {
    return "Account[id=" + id + "]";
  }
}
