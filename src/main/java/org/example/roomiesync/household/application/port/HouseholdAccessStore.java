package org.example.roomiesync.household.application.port;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.example.roomiesync.household.domain.model.*;

public interface HouseholdAccessStore {
  List<Household> householdsForAccount(long accountId);

  Optional<HouseholdRole> role(long householdId, long accountId);

  List<HouseholdMembership> memberships(long householdId);

  boolean memberLinked(long householdId, long memberId);

  void addMembership(long householdId, long accountId, long memberId, HouseholdRole role);

  void changeRole(long householdId, long accountId, HouseholdRole role);

  void removeMembership(long householdId, long memberId);

  void createInvitation(
      long householdId, long memberId, String email, long invitedByAccountId, Instant expiresAt);

  List<HouseholdInvitation> invitationsForEmail(String email, Instant now);

  Optional<HouseholdInvitation> pendingInvitation(long invitationId, String email, Instant now);

  void deleteInvitation(long invitationId);

  void clearInvitation(long memberId);

  void clearExpiredInvitations(Instant now);

  int heavyWorkThreshold(long householdId);

  void updateHeavyWorkThreshold(long householdId, int threshold);

  List<MemberNickname> nicknames(long householdId, long accountId);

  void saveNickname(long householdId, long accountId, long memberId, String nickname);

  void deleteNickname(long householdId, long accountId, long memberId);
}
