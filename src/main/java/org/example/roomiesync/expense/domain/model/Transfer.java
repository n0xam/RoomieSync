package org.example.roomiesync.expense.domain.model;

import java.time.LocalDate;

public record Transfer(
    long id,
    long householdId,
    long fromId,
    long toId,
    LocalDate date,
    long cents,
    String requestKey) {}
