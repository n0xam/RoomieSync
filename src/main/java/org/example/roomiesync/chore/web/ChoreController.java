package org.example.roomiesync.chore.web;

import java.time.*;
import java.util.*;
import org.example.roomiesync.chore.application.dto.RepeatedWork;
import org.example.roomiesync.chore.application.service.ChoreService;
import org.example.roomiesync.household.application.port.MemberDirectory;
import org.springframework.stereotype.Controller;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/groups/{g}/chores")
public class ChoreController {
  private final ChoreService service;
  private final MemberDirectory households;
  private final Clock clock;

  public ChoreController(ChoreService service, MemberDirectory households, Clock clock) {
    this.service = service;
    this.households = households;
    this.clock = clock;
  }

  @GetMapping
  String list(@PathVariable long g, Model m) {
    m.addAttribute("group", households.lockGroup(g));
    m.addAttribute("members", households.members(g));
    m.addAttribute("nicknames", households.nicknames(g));
    m.addAttribute("heavyWorkThreshold", households.heavyWorkThreshold(g));
    m.addAttribute("chores", service.chores(g));
    m.addAttribute("tasks", service.tasks(g));
    m.addAttribute("plans", service.plans(g));
    m.addAttribute("start", LocalDate.now(clock));
    m.addAttribute("end", LocalDate.now(clock).plusDays(6));
    m.addAttribute("today", LocalDate.now(clock));
    return "chore/list";
  }

  @PostMapping
  RedirectView add(@PathVariable long g, @RequestParam String title, @RequestParam int points) {
    service.add(g, title, points);
    return new RedirectView("/groups/" + g + "/chores");
  }

  private List<RepeatedWork> selected(List<Long> selected, Map<String, String> form) {
    var result = new ArrayList<RepeatedWork>();
    if (selected != null)
      for (long id : selected) {
        try {
          result.add(new RepeatedWork(id, Integer.parseInt(form.get("count_" + id))));
        } catch (RuntimeException e) {
          throw new IllegalArgumentException(
              "Kiekvienam pasirinktam darbui nurodykite atlikimų skaičių");
        }
      }
    return result;
  }

  @PostMapping("/preview")
  String preview(
      @PathVariable long g,
      @RequestParam LocalDate start,
      @RequestParam LocalDate end,
      @RequestParam(required = false) List<Long> selected,
      @RequestParam Map<String, String> form,
      Model model) {
    var choices = selected(selected, form);
    model.addAttribute("group", households.lockGroup(g));
    model.addAttribute("members", households.members(g));
    model.addAttribute("nicknames", households.nicknames(g));
    var draft = service.preview(g, start, end, service.expand(start, end, choices));
    model.addAttribute("draft", draft);
    Map<Long, Long> plannedPoints = new LinkedHashMap<>();
    households.members(g).stream()
        .filter(m -> !m.archived())
        .forEach(m -> plannedPoints.put(m.id(), 0L));
    draft.stream()
        .filter(t -> t.memberId() != null)
        .forEach(t -> plannedPoints.merge(t.memberId(), (long) t.points(), Long::sum));
    model.addAttribute("plannedPoints", plannedPoints);
    model.addAttribute("choices", choices);
    model.addAttribute("start", start);
    model.addAttribute("end", end);
    return "chore/preview";
  }

  @PostMapping("/generate")
  RedirectView generate(
      @PathVariable long g,
      @RequestParam LocalDate start,
      @RequestParam LocalDate end,
      @RequestParam(required = false) List<Long> selected,
      @RequestParam Map<String, String> form) {
    service.generate(g, start, end, service.expand(start, end, selected(selected, form)));
    return new RedirectView("/groups/" + g + "/chores");
  }

  @PostMapping("/{id}/complete")
  RedirectView complete(@PathVariable long g, @PathVariable long id, @RequestParam LocalDate date) {
    service.complete(g, id, date);
    return new RedirectView("/groups/" + g + "/chores");
  }
}
