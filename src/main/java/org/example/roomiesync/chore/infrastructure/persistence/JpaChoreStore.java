package org.example.roomiesync.chore.infrastructure.persistence;

import jakarta.persistence.EntityManager;
import java.util.*;
import org.example.roomiesync.chore.application.port.ChoreStore;
import org.example.roomiesync.chore.domain.model.Chore;
import org.springframework.stereotype.Repository;

@Repository
public class JpaChoreStore implements ChoreStore {
  private final EntityManager em;

  public JpaChoreStore(EntityManager em) {
    this.em = em;
  }

  public Chore save(Chore v) {
    ChoreEntity e = v.id() == 0 ? new ChoreEntity() : em.find(ChoreEntity.class, v.id());
    if (e == null) throw new IllegalArgumentException("Įrašas nerastas");
    e.householdId = v.householdId();
    e.title = v.title();
    e.points = v.points();
    if (v.id() == 0) em.persist(e);
    return map(e);
  }

  public Optional<Chore> find(long id) {
    return Optional.ofNullable(em.find(ChoreEntity.class, id)).map(this::map);
  }

  public List<Chore> inHousehold(long householdId) {
    return em
        .createQuery(
            "select e from ChoreEntity e where e.householdId=:id order by e.id", ChoreEntity.class)
        .setParameter("id", householdId)
        .getResultList()
        .stream()
        .map(this::map)
        .toList();
  }

  private Chore map(ChoreEntity e) {
    return new Chore(e.id, e.householdId, e.title, e.points);
  }

  public void delete(long id) {
    var entity = em.find(ChoreEntity.class, id);
    if (entity != null) {
      em.remove(entity);
      em.flush();
    }
  }
}
