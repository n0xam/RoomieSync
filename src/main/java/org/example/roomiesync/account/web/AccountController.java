package org.example.roomiesync.account.web;

import org.example.roomiesync.account.application.service.AccountService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.view.RedirectView;

@Controller
public class AccountController {
  private final AccountService accounts;

  public AccountController(AccountService accounts) {
    this.accounts = accounts;
  }

  @GetMapping("/login")
  String login(@RequestParam(required = false) String error, Model model) {
    if (error != null) model.addAttribute("loginError", true);
    return "account/login";
  }

  @GetMapping("/register")
  String register() {
    return "account/register";
  }

  @PostMapping("/register")
  RedirectView register(
      @RequestParam String email,
      @RequestParam String displayName,
      @RequestParam String password) {
    accounts.register(email, displayName, password);
    return new RedirectView("/login?registered");
  }
}
