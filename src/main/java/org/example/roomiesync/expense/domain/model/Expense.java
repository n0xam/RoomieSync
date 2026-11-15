package org.example.roomiesync.expense.domain.model;

import java.time.LocalDate;

public record Expense(
    long id,
    long householdId,
    long payerId,
    String description,
    LocalDate date,
    long cents,
    String requestKey) {}
