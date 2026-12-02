package org.example.roomiesync.household.domain.model;

public record HouseholdMembership(
    long householdId, long accountId, long memberId, HouseholdRole role, String email) {}
