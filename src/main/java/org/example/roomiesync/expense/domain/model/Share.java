package org.example.roomiesync.expense.domain.model;

public record Share(long id, long householdId, long expenseId, long memberId, long cents) {}
