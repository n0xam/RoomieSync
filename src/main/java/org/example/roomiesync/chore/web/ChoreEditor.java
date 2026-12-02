package org.example.roomiesync.chore.web;

import java.time.LocalDate;
import org.example.roomiesync.chore.application.service.ChoreService;
import org.example.roomiesync.household.application.port.MemberDirectory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/groups/{g}/chores")
public class ChoreEditor {
  private final ChoreService service;
  private final MemberDirectory households;

  public ChoreEditor(ChoreService service, MemberDirectory households) {
    this.service = service;
    this.households = households;
  }

  @GetMapping("/{id}/edit")
  String edit(@PathVariable long g, @PathVariable long id, Model m) {
    m.addAttribute("group", households.lockGroup(g));
    m.addAttribute(
        "item",
        service.chores(g).stream()
            .filter(c -> c.id() == id)
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Darbas nerastas")));
    return "chore/edit";
  }

  @PostMapping("/{id}/edit")
  String save(
      @PathVariable long g,
      @PathVariable long id,
      @RequestParam String title,
      @RequestParam int points) {
    service.editChore(g, id, title, points);
    return back(g);
  }

  @PostMapping("/{id}/delete")
  String delete(@PathVariable long g, @PathVariable long id) {
    service.deleteChore(g, id);
    return back(g);
  }

  @PostMapping("/plans/{id}/delete")
  String deletePlan(@PathVariable long g, @PathVariable long id) {
    service.deletePlan(g, id);
    return back(g);
  }

  @GetMapping("/tasks/{id}/edit")
  String task(@PathVariable long g, @PathVariable long id, Model m) {
    m.addAttribute("group", households.lockGroup(g));
    m.addAttribute("members", households.members(g));
    m.addAttribute("nicknames", households.nicknames(g));
    m.addAttribute(
        "item",
        service.tasks(g).stream()
            .filter(t -> t.id() == id)
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Paskyrimas nerastas")));
    return "chore/task-edit";
  }

  @PostMapping("/tasks/{id}/edit")
  String taskSave(
      @PathVariable long g,
      @PathVariable long id,
      @RequestParam(required = false) Long member,
      @RequestParam LocalDate due,
      @RequestParam int points,
      @RequestParam(required = false) LocalDate completed) {
    service.editTask(g, id, member, due, points, completed);
    return back(g);
  }

  @PostMapping("/tasks/{id}/delete")
  String taskDelete(@PathVariable long g, @PathVariable long id) {
    service.deleteTask(g, id);
    return back(g);
  }

  private String back(long g) {
    return "redirect:/groups/" + g + "/chores";
  }
}
