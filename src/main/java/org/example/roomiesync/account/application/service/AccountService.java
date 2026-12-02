package org.example.roomiesync.account.application.service;

import java.nio.charset.StandardCharsets;
import org.example.roomiesync.account.application.port.AccountStore;
import org.example.roomiesync.account.domain.model.Account;
import org.example.roomiesync.account.domain.model.AccountEmail;
import org.example.roomiesync.shared.domain.TextValidation;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {
  private final AccountStore store;
  private final PasswordEncoder passwords;

  public AccountService(AccountStore store, PasswordEncoder passwords) {
    this.store = store;
    this.passwords = passwords;
  }

  @Transactional
  public Account register(String email, String displayName, String password) {
    email = AccountEmail.normalize(email);
    displayName = TextValidation.required(displayName);
    if (password == null
        || password.isBlank()
        || password.length() < 12
        || password.getBytes(StandardCharsets.UTF_8).length > 72) {
      throw new IllegalArgumentException(
          "Slaptažodis turi būti bent 12 simbolių ir ne daugiau kaip 72 UTF-8 baitų.");
    }
    try {
      return store.create(email, displayName, passwords.encode(password));
    } catch (DuplicateKeyException e) {
      throw new IllegalArgumentException(
          "Šiuo el. paštu registruotis nepavyko. Pabandykite prisijungti.");
    }
  }

}
