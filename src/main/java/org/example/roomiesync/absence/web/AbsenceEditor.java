package org.example.roomiesync.absence.web;

import java.time.LocalDate;
import org.example.roomiesync.absence.application.service.AbsenceService;
import org.example.roomiesync.household.application.port.MemberDirectory;
import org.springframework.stereotype.Controller;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/groups/{g}/absences/{id}/edit")
public class AbsenceEditor {
  private final AbsenceService service;
  private final MemberDirectory households;

  public AbsenceEditor(AbsenceService service, MemberDirectory households) {
    this.service = service;
    this.households = households;
  }

  @GetMapping
  String edit(@PathVariable long g, @PathVariable long id, Model m) {
    m.addAttribute("group", households.lockGroup(g));
    m.addAttribute("members", households.members(g));
    m.addAttribute("nicknames", households.nicknames(g));
    m.addAttribute(
        "item",
        service.list(g).stream()
            .filter(a -> a.id() == id)
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Išvykimas nerastas")));
    return "absence/edit";
  }

  @PostMapping
  RedirectView save(
      @PathVariable long g,
      @PathVariable long id,
      @RequestParam long member,
      @RequestParam LocalDate start,
      @RequestParam LocalDate end) {
    service.edit(g, id, member, start, end);
    return new RedirectView("/groups/" + g + "/absences");
  }
}
