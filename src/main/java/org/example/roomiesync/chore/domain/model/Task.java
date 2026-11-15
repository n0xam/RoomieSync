package org.example.roomiesync.chore.domain.model;

import java.time.LocalDate;

public record Task(
    long id,
    long householdId,
    long planId,
    long choreId,
    String title,
    int points,
    LocalDate dueDate,
    Long memberId,
    LocalDate completedDate,
    String reason) {}
