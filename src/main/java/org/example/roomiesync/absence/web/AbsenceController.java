package org.example.roomiesync.absence.web;

import java.time.LocalDate;
import org.example.roomiesync.absence.application.service.AbsenceService;
import org.example.roomiesync.household.application.port.MemberDirectory;
import org.springframework.stereotype.Controller;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/groups/{g}/absences")
public class AbsenceController {
  private final AbsenceService service;
  private final MemberDirectory households;

  public AbsenceController(AbsenceService service, MemberDirectory households) {
    this.service = service;
    this.households = households;
  }

  @GetMapping
  String list(@PathVariable long g, Model m) {
    m.addAttribute("group", households.lockGroup(g));
    m.addAttribute("members", households.members(g));
    m.addAttribute("nicknames", households.nicknames(g));
    m.addAttribute("absences", service.list(g));
    return "absence/list";
  }

  @PostMapping
  RedirectView add(
      @PathVariable long g,
      @RequestParam long member,
      @RequestParam LocalDate start,
      @RequestParam LocalDate end) {
    service.add(g, member, start, end);
    return new RedirectView("/groups/" + g + "/absences");
  }

  @PostMapping("/{id}/delete")
  RedirectView delete(@PathVariable long g, @PathVariable long id) {
    service.delete(g, id);
    return new RedirectView("/groups/" + g + "/absences");
  }
}
