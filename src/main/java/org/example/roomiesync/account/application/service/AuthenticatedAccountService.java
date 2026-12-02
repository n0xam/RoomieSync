package org.example.roomiesync.account.application.service;

import org.example.roomiesync.account.application.port.AccountStore;
import org.example.roomiesync.account.application.port.CurrentAccountProvider;
import org.example.roomiesync.account.domain.model.Account;
import org.example.roomiesync.account.domain.model.AccountEmail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class AuthenticatedAccountService implements CurrentAccountProvider {
  private final AccountStore store;

  public AuthenticatedAccountService(AccountStore store) {
    this.store = store;
  }

  @Override
  public Account current() {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || !authentication.isAuthenticated()
        || authentication instanceof AnonymousAuthenticationToken) {
      throw new AccessDeniedException("Prisijunkite prie paskyros.");
    }
    return store
        .byEmail(AccountEmail.normalize(authentication.getName()))
        .orElseThrow(() -> new AccessDeniedException("Paskyra nepasiekiama."));
  }
}
