package org.example.roomiesync.chore.infrastructure.persistence;

import jakarta.persistence.EntityManager;
import java.util.*;
import org.example.roomiesync.chore.application.port.TaskStore;
import org.example.roomiesync.chore.domain.model.Task;
import org.springframework.stereotype.Repository;

@Repository
public class JpaTaskStore implements TaskStore {
  private final EntityManager em;

  public JpaTaskStore(EntityManager em) {
    this.em = em;
  }

  public Task save(Task v) {
    TaskEntity e = v.id() == 0 ? new TaskEntity() : em.find(TaskEntity.class, v.id());
    if (e == null) throw new IllegalArgumentException("Įrašas nerastas");
    e.householdId = v.householdId();
    e.planId = v.planId();
    e.choreId = v.choreId();
    e.title = v.title();
    e.points = v.points();
    e.dueDate = v.dueDate();
    e.memberId = v.memberId();
    e.completedDate = v.completedDate();
    e.reason = v.reason();
    if (v.id() == 0) em.persist(e);
    return map(e);
  }

  public Optional<Task> find(long id) {
    return Optional.ofNullable(em.find(TaskEntity.class, id)).map(this::map);
  }

  public List<Task> inHousehold(long householdId) {
    return em
        .createQuery(
            "select e from TaskEntity e where e.householdId=:id order by e.id", TaskEntity.class)
        .setParameter("id", householdId)
        .getResultList()
        .stream()
        .map(this::map)
        .toList();
  }

  private Task map(TaskEntity e) {
    return new Task(
        e.id,
        e.householdId,
        e.planId,
        e.choreId,
        e.title,
        e.points,
        e.dueDate,
        e.memberId,
        e.completedDate,
        e.reason);
  }

  public void delete(long id) {
    var entity = em.find(TaskEntity.class, id);
    if (entity != null) {
      em.remove(entity);
      em.flush();
    }
  }
}
