package org.example.roomiesync.expense.infrastructure.persistence;

import jakarta.persistence.EntityManager;
import java.util.*;
import org.example.roomiesync.expense.application.port.ExpenseStore;
import org.example.roomiesync.expense.domain.model.Expense;
import org.springframework.stereotype.Repository;

@Repository
public class JpaExpenseStore implements ExpenseStore {
  private final EntityManager em;

  public JpaExpenseStore(EntityManager em) {
    this.em = em;
  }

  public Expense save(Expense v) {
    ExpenseEntity e = v.id() == 0 ? new ExpenseEntity() : em.find(ExpenseEntity.class, v.id());
    if (e == null) throw new IllegalArgumentException("Įrašas nerastas");
    e.householdId = v.householdId();
    e.payerId = v.payerId();
    e.description = v.description();
    e.date = v.date();
    e.cents = v.cents();
    e.requestKey = v.requestKey();
    if (v.id() == 0) em.persist(e);
    return map(e);
  }

  public Optional<Expense> find(long id) {
    return Optional.ofNullable(em.find(ExpenseEntity.class, id)).map(this::map);
  }

  public List<Expense> inHousehold(long householdId) {
    return em
        .createQuery(
            "select e from ExpenseEntity e where e.householdId=:id order by e.id",
            ExpenseEntity.class)
        .setParameter("id", householdId)
        .getResultList()
        .stream()
        .map(this::map)
        .toList();
  }

  private Expense map(ExpenseEntity e) {
    return new Expense(
        e.id, e.householdId, e.payerId, e.description, e.date, e.cents, e.requestKey);
  }

  public void delete(long id) {
    var entity = em.find(ExpenseEntity.class, id);
    if (entity != null) {
      em.remove(entity);
      em.flush();
    }
  }
}
