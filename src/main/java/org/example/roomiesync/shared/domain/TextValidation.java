package org.example.roomiesync.shared.domain;

public final class TextValidation {
  private TextValidation() {}

  public static String required(String value) {
    if (value == null || value.isBlank() || value.trim().length() > 200)
      throw new IllegalArgumentException("Įveskite nuo 1 iki 200 simbolių");
    return value.trim();
  }
}
