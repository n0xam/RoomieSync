package org.example.roomiesync.account.application.port;

import java.util.Optional;
import org.example.roomiesync.account.domain.model.Account;

public interface AccountStore {
  Optional<Account> byEmail(String email);

  Account create(String email, String displayName, String passwordHash);
}
