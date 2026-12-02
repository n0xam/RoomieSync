package org.example.roomiesync.account.domain.model;

import java.util.Locale;

public final class AccountEmail {
  private AccountEmail() {}

  public static String normalize(String value) {
    String email = value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
    if (email.length() > 254 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
      throw new IllegalArgumentException("Įveskite tinkamą el. pašto adresą.");
    }
    return email;
  }
}
