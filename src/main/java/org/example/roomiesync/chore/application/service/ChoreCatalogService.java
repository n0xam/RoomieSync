package org.example.roomiesync.chore.application.service;

import java.time.*;
import java.util.*;
import org.example.roomiesync.chore.application.dto.*;
import org.example.roomiesync.chore.application.port.*;
import org.example.roomiesync.chore.domain.model.*;
import org.example.roomiesync.household.application.port.MemberDirectory;
import org.example.roomiesync.shared.domain.TextValidation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ChoreCatalogService {
  private final ChoreStore chores;
  private final TaskStore tasks;
  private final MemberDirectory households;
  private final ChoreQueries queries;

  public ChoreCatalogService(
      ChoreStore chores, TaskStore tasks, MemberDirectory households, ChoreQueries queries) {
    this.chores = chores;
    this.tasks = tasks;
    this.households = households;
    this.queries = queries;
  }

  public void editChore(long g, long id, String title, int points) {
    if (queries.chores(g).stream().noneMatch(c -> c.id() == id))
      throw new IllegalArgumentException("Darbas nerastas");
    if (points <= 0 || points > 10000)
      throw new IllegalArgumentException("Taškai turi būti nuo 1 iki 10000");
    chores.save(new Chore(id, g, TextValidation.required(title), points));
  }

  public void deleteChore(long g, long id) {
    if (queries.chores(g).stream().noneMatch(c -> c.id() == id))
      throw new IllegalArgumentException("Darbas nerastas");
    queries.tasks(g).stream().filter(t -> t.choreId() == id).forEach(t -> tasks.delete(t.id()));
    chores.delete(id);
  }

  public void add(long g, String title, int points) {
    households.lockGroup(g);
    if (points <= 0 || points > 10000)
      throw new IllegalArgumentException("Taškai turi būti nuo 1 iki 10000");
    chores.save(new Chore(0, g, TextValidation.required(title), points));
  }
}
