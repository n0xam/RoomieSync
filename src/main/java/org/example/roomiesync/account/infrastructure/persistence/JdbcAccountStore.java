package org.example.roomiesync.account.infrastructure.persistence;

import java.util.Optional;
import org.example.roomiesync.account.application.port.AccountStore;
import org.example.roomiesync.account.domain.model.Account;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcAccountStore implements AccountStore {
  private final JdbcTemplate jdbc;

  public JdbcAccountStore(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<Account> byEmail(String email) {
    return jdbc.query(
            "select id, email, display_name, password_hash from accounts where email = ?",
            (rs, row) ->
                new Account(
                    rs.getLong("id"),
                    rs.getString("email"),
                    rs.getString("display_name"),
                    rs.getString("password_hash")),
            email)
        .stream()
        .findFirst();
  }

  @Override
  public Account create(String email, String displayName, String passwordHash) {
    Long id =
        jdbc.queryForObject(
            "insert into accounts(email, display_name, password_hash) values (?, ?, ?) returning id",
            Long.class,
            email,
            displayName,
            passwordHash);
    return new Account(id, email, displayName, passwordHash);
  }
}
