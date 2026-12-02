package org.example.roomiesync.household.infrastructure.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.example.roomiesync.household.application.port.HouseholdAccessStore;
import org.example.roomiesync.household.domain.model.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcHouseholdAccessStore implements HouseholdAccessStore {
  private final JdbcTemplate jdbc;

  public JdbcHouseholdAccessStore(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public List<Household> householdsForAccount(long accountId) {
    return jdbc.query(
        """
        select h.id, h.name
        from households h join memberships m on m.household_id = h.id
        where m.account_id = ?
        order by h.id
        """,
        (rs, row) -> new Household(rs.getLong("id"), rs.getString("name")),
        accountId);
  }

  @Override
  public Optional<HouseholdRole> role(long householdId, long accountId) {
    return jdbc.query(
            "select role from memberships where household_id = ? and account_id = ?",
            (rs, row) -> HouseholdRole.valueOf(rs.getString("role")),
            householdId,
            accountId)
        .stream()
        .findFirst();
  }

  @Override
  public List<HouseholdMembership> memberships(long householdId) {
    return jdbc.query(
        """
        select m.household_id, m.account_id, m.member_id, m.role, a.email
        from memberships m join accounts a on a.id = m.account_id
        where m.household_id = ?
        order by m.member_id
        """,
        (rs, row) ->
            new HouseholdMembership(
                rs.getLong("household_id"),
                rs.getLong("account_id"),
                rs.getLong("member_id"),
                HouseholdRole.valueOf(rs.getString("role")),
                rs.getString("email")),
        householdId);
  }

  @Override
  public boolean memberLinked(long householdId, long memberId) {
    Integer count =
        jdbc.queryForObject(
            "select count(*) from memberships where household_id = ? and member_id = ?",
            Integer.class,
            householdId,
            memberId);
    return count != null && count > 0;
  }

  @Override
  public void addMembership(long householdId, long accountId, long memberId, HouseholdRole role) {
    jdbc.update(
        "insert into memberships(household_id, account_id, member_id, role) values (?, ?, ?, ?)",
        householdId,
        accountId,
        memberId,
        role.name());
  }

  @Override
  public void changeRole(long householdId, long accountId, HouseholdRole role) {
    jdbc.update(
        "update memberships set role = ? where household_id = ? and account_id = ?",
        role.name(),
        householdId,
        accountId);
  }

  @Override
  public void removeMembership(long householdId, long memberId) {
    jdbc.update(
        "delete from memberships where household_id = ? and member_id = ?",
        householdId,
        memberId);
  }

  @Override
  public void createInvitation(
      long householdId, long memberId, String email, long invitedByAccountId, Instant expiresAt) {
    jdbc.update(
        """
        insert into invitations(household_id, member_id, email, invited_by_account_id, expires_at)
        values (?, ?, ?, ?, ?)
        """,
        householdId,
        memberId,
        email,
        invitedByAccountId,
        Timestamp.from(expiresAt));
  }

  @Override
  public List<HouseholdInvitation> invitationsForEmail(String email, Instant now) {
    return jdbc.query(
            """
            select i.id, i.household_id, h.name as household_name, i.member_id,
                   i.email, a.display_name as invited_by
            from invitations i
            join households h on h.id = i.household_id
            join accounts a on a.id = i.invited_by_account_id
            where i.email = ? and i.expires_at > ?
            order by i.id
            """,
            this::mapInvitation,
            email,
            Timestamp.from(now));
  }

  @Override
  public Optional<HouseholdInvitation> pendingInvitation(
      long invitationId, String email, Instant now) {
    return jdbc.query(
            """
            select i.id, i.household_id, h.name as household_name, i.member_id,
                   i.email, a.display_name as invited_by
            from invitations i
            join households h on h.id = i.household_id
            join accounts a on a.id = i.invited_by_account_id
            where i.id = ? and i.email = ? and i.expires_at > ?
            for update of i
            """,
            this::mapInvitation,
            invitationId,
            email,
            Timestamp.from(now))
        .stream()
        .findFirst();
  }

  private HouseholdInvitation mapInvitation(java.sql.ResultSet rs, int row)
      throws java.sql.SQLException {
    return new HouseholdInvitation(
        rs.getLong("id"),
        rs.getLong("household_id"),
        rs.getString("household_name"),
        rs.getLong("member_id"),
        rs.getString("email"),
        rs.getString("invited_by"));
  }

  @Override
  public void deleteInvitation(long invitationId) {
    jdbc.update("delete from invitations where id = ?", invitationId);
  }

  @Override
  public void clearInvitation(long memberId) {
    jdbc.update("delete from invitations where member_id = ?", memberId);
  }

  @Override
  public void clearExpiredInvitations(Instant now) {
    jdbc.update("delete from invitations where expires_at <= ?", Timestamp.from(now));
  }

  @Override
  public int heavyWorkThreshold(long householdId) {
    Integer threshold =
        jdbc.queryForObject(
            "select heavy_work_threshold from households where id = ?",
            Integer.class,
            householdId);
    if (threshold == null) throw new IllegalArgumentException("Namų ūkis nerastas.");
    return threshold;
  }

  @Override
  public void updateHeavyWorkThreshold(long householdId, int threshold) {
    jdbc.update(
        "update households set heavy_work_threshold = ? where id = ?", threshold, householdId);
  }

  @Override
  public List<MemberNickname> nicknames(long householdId, long accountId) {
    return jdbc.query(
        """
        select member_id, nickname
        from member_nicknames
        where household_id = ? and account_id = ?
        order by member_id
        """,
        (rs, row) -> new MemberNickname(rs.getLong("member_id"), rs.getString("nickname")),
        householdId,
        accountId);
  }

  @Override
  public void saveNickname(long householdId, long accountId, long memberId, String nickname) {
    jdbc.update(
        """
        insert into member_nicknames(household_id, account_id, member_id, nickname)
        values (?, ?, ?, ?)
        on conflict (household_id, account_id, member_id)
        do update set nickname = excluded.nickname
        """,
        householdId,
        accountId,
        memberId,
        nickname);
  }

  @Override
  public void deleteNickname(long householdId, long accountId, long memberId) {
    jdbc.update(
        "delete from member_nicknames where household_id = ? and account_id = ? and member_id = ?",
        householdId,
        accountId,
        memberId);
  }
}
