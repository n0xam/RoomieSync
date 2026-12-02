package org.example.roomiesync.household.domain.model;

public record HouseholdInvitation(
    long id, long householdId, String householdName, long memberId, String email, String invitedBy) {}
