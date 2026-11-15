package org.example.roomiesync.household.web;

import org.example.roomiesync.household.application.service.HouseholdService;
import org.springframework.stereotype.Controller;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class HouseholdController {
  @PostMapping("/groups/{g}/members/{id}/archive")
  RedirectView archive(@PathVariable long g, @PathVariable long id, @RequestParam boolean archived) {
    households.archive(g, id, archived);
    return new RedirectView("/groups/" + g);
  }

  @PostMapping("/groups/{g}/rename")
  RedirectView renameGroup(@PathVariable long g, @RequestParam String name) {
    households.renameGroup(g, name);
    return new RedirectView("/groups/" + g);
  }

  @PostMapping("/groups/{g}/delete")
  RedirectView deleteGroup(@PathVariable long g) {
    households.deleteGroup(g);
    return new RedirectView("/");
  }

  private final HouseholdService households;

  public HouseholdController(HouseholdService households) {
    this.households = households;
  }

  @GetMapping("/")
  String index(Model m) {
    m.addAttribute("groups", households.groups());
    return "household/index";
  }

  @PostMapping("/groups")
  RedirectView create(@RequestParam String name) {
    return new RedirectView("/groups/" + households.create(name).id());
  }

  @GetMapping("/groups/{g}")
  String group(@PathVariable long g, Model m) {
    m.addAttribute("group", households.group(g));
    m.addAttribute("members", households.members(g));
    return "household/group";
  }

  @PostMapping("/groups/{g}/members")
  RedirectView add(@PathVariable long g, @RequestParam String name) {
    households.add(g, name);
    return new RedirectView("/groups/" + g);
  }

  @PostMapping("/groups/{g}/members/{id}")
  RedirectView rename(@PathVariable long g, @PathVariable long id, @RequestParam String name) {
    households.rename(g, id, name);
    return new RedirectView("/groups/" + g);
  }
}
