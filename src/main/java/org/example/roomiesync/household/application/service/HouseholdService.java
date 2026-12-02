package org.example.roomiesync.household.application.service;

import java.time.*;
import java.util.*;
import org.example.roomiesync.account.application.port.CurrentAccountProvider;
import org.example.roomiesync.account.domain.model.AccountEmail;
import org.example.roomiesync.household.domain.model.HouseholdInvitation;
import org.example.roomiesync.household.domain.model.HouseholdMembership;
import org.example.roomiesync.household.domain.model.HouseholdRole;
import org.example.roomiesync.household.application.port.HouseholdAccessStore;
import org.example.roomiesync.household.application.port.*;
import org.example.roomiesync.household.domain.model.*;
import org.example.roomiesync.shared.domain.TextValidation;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class HouseholdService implements MemberDirectory {
  private final HouseholdStore groups;
  private final MemberStore members;
  private final HouseholdAccessStore access;
  private final CurrentAccountProvider accounts;
  private final Clock clock;

  public HouseholdService(
      HouseholdStore groups,
      MemberStore members,
      HouseholdAccessStore access,
      CurrentAccountProvider accounts,
      Clock clock) {
    this.groups = groups;
    this.members = members;
    this.access = access;
    this.accounts = accounts;
    this.clock = clock;
  }

  public List<Household> groups() {
    return access.householdsForAccount(accounts.current().id());
  }

  public Household group(long id) {
    return lockGroup(id);
  }

  public Household lockGroup(long id) {
    var account = accounts.current();
    if (access.role(id, account.id()).isEmpty()) {
      throw new AccessDeniedException("Ši grupė nepasiekiama.");
    }
    return groups.findForUpdate(id).orElseThrow(() -> new AccessDeniedException("Grupė nepasiekiama."));
  }

  @Override
  public int heavyWorkThreshold(long id) {
    lockGroup(id);
    return access.heavyWorkThreshold(id);
  }

  @Override
  public void requireAdmin(long id) {
    lockGroup(id);
    var account = accounts.current();
    if (access.role(id, account.id()).orElse(null) != HouseholdRole.ADMIN) {
      throw new AccessDeniedException("Šiam veiksmui reikia administratoriaus rolės.");
    }
  }

  public Household create(String name) {
    var account = accounts.current();
    Household group = groups.save(new Household(0, uniqueName(name, 0)));
    Member owner = members.save(new Member(0, group.id(), account.displayName()));
    access.addMembership(group.id(), account.id(), owner.id(), HouseholdRole.ADMIN);
    return group;
  }

  public void renameGroup(long id, String name) {
    group(id);
    requireAdmin(id);
    groups.save(new Household(id, uniqueName(name, id)));
  }

  public void deleteGroup(long id) {
    group(id);
    requireAdmin(id);
    groups.deleteWithContents(id);
  }

  private String uniqueName(String value, long excludedId) {
    String name = TextValidation.required(value);
    if (access.householdsForAccount(accounts.current().id()).stream()
        .anyMatch(g -> g.id() != excludedId && g.name().trim().equalsIgnoreCase(name))) {
      throw new IllegalArgumentException("Grupė tokiu pavadinimu jau egzistuoja");
    }
    return name;
  }

  public List<Member> members(long group) {
    group(group);
    return members.inHousehold(group);
  }

  public Member member(long group, long id) {
    return members(group).stream()
        .filter(m -> m.id() == id)
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Narys nepriklauso grupei"));
  }

  public void setHeavyWorkThreshold(long group, int threshold) {
    requireAdmin(group);
    if (threshold < 1 || threshold > 10000)
      throw new IllegalArgumentException("Sunkaus darbo riba turi būti nuo 1 iki 10000 taškų.");
    access.updateHeavyWorkThreshold(group, threshold);
  }

  @Override
  public Map<Long, String> nicknames(long group) {
    lockGroup(group);
    return access.nicknames(group, accounts.current().id()).stream()
        .collect(
            java.util.stream.Collectors.toUnmodifiableMap(
                org.example.roomiesync.household.domain.model.MemberNickname::memberId,
                org.example.roomiesync.household.domain.model.MemberNickname::nickname));
  }

  public void setNickname(long group, long memberId, String nickname) {
    lockGroup(group);
    member(group, memberId);
    long accountId = accounts.current().id();
    if (nickname == null || nickname.isBlank()) {
      access.deleteNickname(group, accountId, memberId);
      return;
    }
    String value = nickname.strip();
    if (value.length() > 80)
      throw new IllegalArgumentException("Slapyvardis negali būti ilgesnis nei 80 simbolių.");
    access.saveNickname(group, accountId, memberId, value);
  }

  public Member add(long group, String name) {
    group(group);
    requireAdmin(group);
    return members.save(new Member(0, group, TextValidation.required(name)));
  }

  public void rename(long group, long id, String name) {
    requireAdmin(group);
    var old = member(group, id);
    members.save(new Member(id, group, TextValidation.required(name), old.archived()));
  }

  public void archive(long group, long id, boolean archived) {
    requireAdmin(group);
    var old = member(group, id);
    members.save(new Member(id, group, old.name(), archived));
  }

  public List<HouseholdMembership> memberships(long group) {
    lockGroup(group);
    return access.memberships(group);
  }

  public List<Member> availableMembers(long group) {
    Set<Long> linked =
        memberships(group).stream().map(HouseholdMembership::memberId).collect(java.util.stream.Collectors.toSet());
    return members(group).stream().filter(m -> !linked.contains(m.id())).toList();
  }

  public boolean isAdmin(long group) {
    return access.role(group, accounts.current().id()).orElse(null) == HouseholdRole.ADMIN;
  }

  public void changeRole(long group, long memberId, HouseholdRole role) {
    requireAdmin(group);
    if (role == null) throw new IllegalArgumentException("Pasirinkite rolę.");
    var membership =
        access.memberships(group).stream()
            .filter(m -> m.memberId() == memberId)
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Paskyros narystė nerasta."));
    if (membership.role() == HouseholdRole.ADMIN
        && role != HouseholdRole.ADMIN
        && access.memberships(group).stream()
                .filter(m -> m.role() == HouseholdRole.ADMIN)
                .count()
            == 1) {
      throw new IllegalArgumentException("Namų ūkyje turi likti bent vienas administratorius.");
    }
    access.changeRole(group, membership.accountId(), role);
  }

  public void removeAccess(long group, long memberId) {
    requireAdmin(group);
    var membership =
        access.memberships(group).stream()
            .filter(m -> m.memberId() == memberId)
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Paskyros narystė nerasta."));
    if (membership.role() == HouseholdRole.ADMIN
        && access.memberships(group).stream()
                .filter(m -> m.role() == HouseholdRole.ADMIN)
                .count()
            == 1) {
      throw new IllegalArgumentException("Namų ūkyje turi likti bent vienas administratorius.");
    }
    Member old = member(group, memberId);
    if (!old.archived()) members.save(new Member(old.id(), group, old.name(), true));
    access.removeMembership(group, memberId);
  }

  public void createInvitation(long group, long memberId, String email) {
    requireAdmin(group);
    var member = member(group, memberId);
    if (member.archived()) throw new IllegalArgumentException("Archyvuoto nario kviesti negalima.");
    if (access.memberLinked(group, memberId))
      throw new IllegalArgumentException("Šis narys jau susietas su paskyra.");
    String normalizedEmail = AccountEmail.normalize(email);
    access.clearInvitation(memberId);
    access.createInvitation(
        group,
        memberId,
        normalizedEmail,
        accounts.current().id(),
        clock.instant().plus(Duration.ofDays(7)));
  }

  public List<HouseholdInvitation> pendingInvitations() {
    Instant now = clock.instant();
    access.clearExpiredInvitations(now);
    return access.invitationsForEmail(accounts.current().email(), now);
  }

  public void acceptInvitation(long invitationId) {
    var account = accounts.current();
    var invitation =
        access
            .pendingInvitation(invitationId, account.email(), clock.instant())
            .orElseThrow(() -> new IllegalArgumentException("Kvietimas nebegalioja."));
    if (access.role(invitation.householdId(), account.id()).isPresent())
      throw new IllegalArgumentException("Jau esate šio namų ūkio narys.");
    groups
        .findForUpdate(invitation.householdId())
        .orElseThrow(() -> new IllegalArgumentException("Kvietimas nebegalioja."));
    var invitedMember =
        members.inHousehold(invitation.householdId()).stream()
            .filter(m -> m.id() == invitation.memberId())
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Kvietimas nebegalioja."));
    if (invitedMember.archived())
      throw new IllegalArgumentException("Kvietimas nebegalioja.");
    if (access.memberLinked(invitation.householdId(), invitedMember.id()))
      throw new IllegalArgumentException("Šis narys jau susietas su paskyra.");
    access.addMembership(
        invitation.householdId(), account.id(), invitedMember.id(), HouseholdRole.MEMBER);
    access.deleteInvitation(invitation.id());
  }

  public void rejectInvitation(long invitationId) {
    var account = accounts.current();
    var invitation =
        access
            .pendingInvitation(invitationId, account.email(), clock.instant())
            .orElseThrow(() -> new IllegalArgumentException("Kvietimas nebegalioja."));
    access.deleteInvitation(invitation.id());
  }
}
