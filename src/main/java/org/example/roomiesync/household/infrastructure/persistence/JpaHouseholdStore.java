package org.example.roomiesync.household.infrastructure.persistence;

import jakarta.persistence.EntityManager;
import java.util.*;
import org.example.roomiesync.household.application.port.HouseholdStore;
import org.example.roomiesync.household.domain.model.Household;
import org.springframework.stereotype.Repository;

@Repository
public class JpaHouseholdStore implements HouseholdStore {
  private final EntityManager em;

  public JpaHouseholdStore(EntityManager em) {
    this.em = em;
  }

  public Household save(Household v) {
    HouseholdEntity e =
        v.id() == 0 ? new HouseholdEntity() : em.find(HouseholdEntity.class, v.id());
    if (e == null) throw new IllegalArgumentException("Įrašas nerastas");
    e.name = v.name();
    if (v.id() == 0) em.persist(e);
    return map(e);
  }

  public Optional<Household> find(long id) {
    return Optional.ofNullable(em.find(HouseholdEntity.class, id)).map(this::map);
  }

  public Optional<Household> findForUpdate(long id) {
    return Optional.ofNullable(
            em.find(HouseholdEntity.class, id, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE))
        .map(this::map);
  }

  public List<Household> all() {
    return em
        .createQuery("select e from HouseholdEntity e order by e.id", HouseholdEntity.class)
        .getResultList()
        .stream()
        .map(this::map)
        .toList();
  }

  private Household map(HouseholdEntity e) {
    return new Household(e.id, e.name);
  }

  public void deleteWithContents(long id) {
    em.flush();
    for (String table :
        List.of(
            "shares",
            "transfers",
            "expenses",
            "tasks",
            "week_plans",
            "chores",
            "absences",
            "members")) {
      em.createNativeQuery("delete from " + table + " where household_id = :id")
          .setParameter("id", id)
          .executeUpdate();
    }
    em.createNativeQuery("delete from households where id = :id")
        .setParameter("id", id)
        .executeUpdate();
    em.clear();
  }
}
