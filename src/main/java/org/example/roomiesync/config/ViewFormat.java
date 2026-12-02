package org.example.roomiesync.config;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.example.roomiesync.household.domain.model.Member;
import org.springframework.stereotype.Component;

// Referenced from Thymeleaf expressions as @view.name(...) and @view.money(...).
@SuppressWarnings("unused")
@Component("view")
public class ViewFormat {
  public String name(List<Member> members, Long id) {
    return name(members, id, Map.of());
  }

  public String name(List<Member> members, Long id, Map<Long, String> nicknames) {
    return id == null
        ? "Nepriskirta"
        : members.stream()
            .filter(m -> m.id() == id)
            .map(
                m ->
                    nicknames.getOrDefault(id, m.name())
                        + (m.archived() ? " (archyvuotas)" : ""))
            .findFirst()
            .orElse("Nežinomas narys");
  }

  public String money(long cents) {
    return BigDecimal.valueOf(cents, 2).toPlainString() + " €";
  }
}
