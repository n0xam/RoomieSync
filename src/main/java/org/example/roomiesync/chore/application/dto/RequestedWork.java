package org.example.roomiesync.chore.application.dto;

import java.time.LocalDate;

public record RequestedWork(long choreId, LocalDate date) {}
