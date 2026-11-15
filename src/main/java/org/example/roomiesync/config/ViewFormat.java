package org.example.roomiesync.config;

import java.math.BigDecimal;
import java.util.List;
import org.example.roomiesync.household.domain.model.Member;
import org.springframework.stereotype.Component;

// Referenced from Thymeleaf expressions as @view.name(...) and @view.money(...).
@SuppressWarnings("unused")
@Component("view")
public class ViewFormat {
  public String name(List<Member> members, Long id) {
    return id == null
        ? "Nepriskirta"
        : members.stream()
            .filter(m -> m.id() == id)
            .map(m -> m.name() + (m.archived() ? " (archyvuotas)" : ""))
            .findFirst()
            .orElse("Nežinomas narys");
  }

  public String money(long cents) {
    return BigDecimal.valueOf(cents, 2).toPlainString() + " €";
  }
}
