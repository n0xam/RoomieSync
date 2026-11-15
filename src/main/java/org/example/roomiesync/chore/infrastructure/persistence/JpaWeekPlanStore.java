package org.example.roomiesync.chore.infrastructure.persistence;

import jakarta.persistence.EntityManager;
import java.util.*;
import org.example.roomiesync.chore.application.port.WeekPlanStore;
import org.example.roomiesync.chore.domain.model.WeekPlan;
import org.springframework.stereotype.Repository;

@Repository
public class JpaWeekPlanStore implements WeekPlanStore {
  private final EntityManager em;

  public JpaWeekPlanStore(EntityManager em) {
    this.em = em;
  }

  public WeekPlan save(WeekPlan v) {
    WeekPlanEntity e = v.id() == 0 ? new WeekPlanEntity() : em.find(WeekPlanEntity.class, v.id());
    if (e == null) throw new IllegalArgumentException("Įrašas nerastas");
    e.householdId = v.householdId();
    e.week = v.week();
    e.endDate = v.endDate();
    if (v.id() == 0) em.persist(e);
    return map(e);
  }

  public Optional<WeekPlan> find(long id) {
    return Optional.ofNullable(em.find(WeekPlanEntity.class, id)).map(this::map);
  }

  public List<WeekPlan> inHousehold(long householdId) {
    return em
        .createQuery(
            "select e from WeekPlanEntity e where e.householdId=:id order by e.id",
            WeekPlanEntity.class)
        .setParameter("id", householdId)
        .getResultList()
        .stream()
        .map(this::map)
        .toList();
  }

  private WeekPlan map(WeekPlanEntity e) {
    return new WeekPlan(e.id, e.householdId, e.week, e.endDate);
  }

  public void delete(long id) {
    var entity = em.find(WeekPlanEntity.class, id);
    if (entity != null) {
      em.remove(entity);
      em.flush();
    }
  }
}
