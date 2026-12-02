package org.example.roomiesync.household.web;

import org.example.roomiesync.household.application.service.HouseholdService;
import org.springframework.stereotype.Controller;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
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

  @PostMapping("/groups/{g}/members/{id}/role")
  RedirectView changeRole(
      @PathVariable long g,
      @PathVariable long id,
      @RequestParam org.example.roomiesync.household.domain.model.HouseholdRole role) {
    households.changeRole(g, id, role);
    return new RedirectView("/groups/" + g);
  }

  @PostMapping("/groups/{g}/members/{id}/access")
  RedirectView removeAccess(@PathVariable long g, @PathVariable long id) {
    households.removeAccess(g, id);
    return new RedirectView("/groups/" + g);
  }

  @PostMapping("/groups/{g}/invitations")
  RedirectView invite(
      @PathVariable long g,
      @RequestParam long member,
      @RequestParam String email,
      RedirectAttributes redirect) {
    households.createInvitation(g, member, email);
    redirect.addFlashAttribute("invitationSent", true);
    return new RedirectView("/groups/" + g);
  }

  @PostMapping("/invitations/accept")
  RedirectView acceptInvitation(@RequestParam long invitationId) {
    households.acceptInvitation(invitationId);
    return new RedirectView("/");
  }

  @PostMapping("/invitations/reject")
  RedirectView rejectInvitation(@RequestParam long invitationId) {
    households.rejectInvitation(invitationId);
    return new RedirectView("/");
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
    m.addAttribute("invitations", households.pendingInvitations());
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
    m.addAttribute("memberships", households.memberships(g));
    m.addAttribute("availableMembers", households.availableMembers(g));
    m.addAttribute("admin", households.isAdmin(g));
    m.addAttribute("nicknames", households.nicknames(g));
    m.addAttribute("heavyWorkThreshold", households.heavyWorkThreshold(g));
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

  @PostMapping("/groups/{g}/members/{id}/nickname")
  RedirectView nickname(
      @PathVariable long g, @PathVariable long id, @RequestParam(required = false) String nickname) {
    households.setNickname(g, id, nickname);
    return new RedirectView("/groups/" + g);
  }

  @PostMapping("/groups/{g}/settings/heavy-work-threshold")
  RedirectView heavyWorkThreshold(
      @PathVariable long g, @RequestParam int threshold) {
    households.setHeavyWorkThreshold(g, threshold);
    return new RedirectView("/groups/" + g);
  }
}
