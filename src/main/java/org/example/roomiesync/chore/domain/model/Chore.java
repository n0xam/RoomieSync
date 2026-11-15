package org.example.roomiesync.chore.domain.model;

public record Chore(long id, long householdId, String title, int points) {}
