package org.example.roomiesync.chore.domain.model;

import java.time.LocalDate;

public record WeekPlan(long id, long householdId, LocalDate week, LocalDate endDate) {}
