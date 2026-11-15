package org.example.roomiesync.household.application.service;

import java.util.*;
import org.example.roomiesync.household.application.port.*;
import org.example.roomiesync.household.domain.model.*;
import org.example.roomiesync.shared.domain.TextValidation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class HouseholdService implements MemberDirectory {
  private final HouseholdStore groups;
  private final MemberStore members;

  public HouseholdService(HouseholdStore groups, MemberStore members) {
    this.groups = groups;
    this.members = members;
  }

  public List<Household> groups() {
    return groups.all();
  }

  public Household group(long id) {
    return lockGroup(id);
  }

  public Household lockGroup(long id) {
    return groups
        .findForUpdate(id)
        .orElseThrow(() -> new IllegalArgumentException("Grupė nerasta"));
  }

  public Household create(String name) {
    return groups.save(new Household(0, uniqueName(name, 0)));
  }

  public void renameGroup(long id, String name) {
    group(id);
    groups.save(new Household(id, uniqueName(name, id)));
  }

  public void deleteGroup(long id) {
    group(id);
    groups.deleteWithContents(id);
  }

  private String uniqueName(String value, long excludedId) {
    String name = TextValidation.required(value);
    if (groups.all().stream()
        .anyMatch(g -> g.id() != excludedId && g.name().trim().equalsIgnoreCase(name))) {
      throw new IllegalArgumentException("Grupė tokiu pavadinimu jau egzistuoja");
    }
    return name;
  }

  public List<Member> members(long group) {
    group(group);
    return members.inHousehold(group);
  }

  public Member member(long group, long id) {
    return members(group).stream()
        .filter(m -> m.id() == id)
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Narys nepriklauso grupei"));
  }

  public Member add(long group, String name) {
    group(group);
    return members.save(new Member(0, group, TextValidation.required(name)));
  }

  public void rename(long group, long id, String name) {
    var old = member(group, id);
    members.save(new Member(id, group, TextValidation.required(name), old.archived()));
  }

  public void archive(long group, long id, boolean archived) {
    var old = member(group, id);
    members.save(new Member(id, group, old.name(), archived));
  }
}
