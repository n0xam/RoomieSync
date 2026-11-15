package org.example.roomiesync.expense.domain.model;

public record Payment(long from, long to, long cents) {
  public Payment {
    if (from == to || cents <= 0) throw new IllegalArgumentException("Netinkamas pervedimas");
  }
}
