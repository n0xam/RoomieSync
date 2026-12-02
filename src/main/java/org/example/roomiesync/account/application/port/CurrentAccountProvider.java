package org.example.roomiesync.account.application.port;

import org.example.roomiesync.account.domain.model.Account;

public interface CurrentAccountProvider {
  Account current();
}
