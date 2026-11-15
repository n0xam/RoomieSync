package org.example.roomiesync.absence.infrastructure.persistence;

import jakarta.persistence.EntityManager;
import java.util.*;
import org.example.roomiesync.absence.application.port.AbsenceStore;
import org.example.roomiesync.absence.domain.model.Absence;
import org.springframework.stereotype.Repository;

@Repository
public class JpaAbsenceStore implements AbsenceStore {
  private final EntityManager em;

  public JpaAbsenceStore(EntityManager em) {
    this.em = em;
  }

  public Absence save(Absence v) {
    AbsenceEntity e = v.id() == 0 ? new AbsenceEntity() : em.find(AbsenceEntity.class, v.id());
    if (e == null) throw new IllegalArgumentException("Įrašas nerastas");
    e.householdId = v.householdId();
    e.memberId = v.memberId();
    e.startDate = v.startDate();
    e.endDate = v.endDate();
    if (v.id() == 0) em.persist(e);
    return map(e);
  }

  public Optional<Absence> find(long id) {
    return Optional.ofNullable(em.find(AbsenceEntity.class, id)).map(this::map);
  }

  public List<Absence> inHousehold(long householdId) {
    return em
        .createQuery(
            "select e from AbsenceEntity e where e.householdId=:id order by e.id",
            AbsenceEntity.class)
        .setParameter("id", householdId)
        .getResultList()
        .stream()
        .map(this::map)
        .toList();
  }

  public void delete(long id) {
    var e = em.find(AbsenceEntity.class, id);
    if (e != null) em.remove(e);
  }

  private Absence map(AbsenceEntity e) {
    return new Absence(e.id, e.householdId, e.memberId, e.startDate, e.endDate);
  }
}
