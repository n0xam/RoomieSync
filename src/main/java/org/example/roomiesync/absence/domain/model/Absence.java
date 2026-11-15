package org.example.roomiesync.absence.domain.model;

import java.time.LocalDate;

public record Absence(
    long id, long householdId, long memberId, LocalDate startDate, LocalDate endDate) {}
