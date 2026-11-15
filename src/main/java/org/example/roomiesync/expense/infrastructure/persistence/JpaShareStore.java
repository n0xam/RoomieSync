package org.example.roomiesync.expense.infrastructure.persistence;

import jakarta.persistence.EntityManager;
import java.util.*;
import org.example.roomiesync.expense.application.port.ShareStore;
import org.example.roomiesync.expense.domain.model.Share;
import org.springframework.stereotype.Repository;

@Repository
public class JpaShareStore implements ShareStore {
  private final EntityManager em;

  public JpaShareStore(EntityManager em) {
    this.em = em;
  }

  public Share save(Share v) {
    ShareEntity e = v.id() == 0 ? new ShareEntity() : em.find(ShareEntity.class, v.id());
    if (e == null) throw new IllegalArgumentException("Įrašas nerastas");
    e.householdId = v.householdId();
    e.expenseId = v.expenseId();
    e.memberId = v.memberId();
    e.cents = v.cents();
    if (v.id() == 0) em.persist(e);
    return map(e);
  }

  public Optional<Share> find(long id) {
    return Optional.ofNullable(em.find(ShareEntity.class, id)).map(this::map);
  }

  public List<Share> inHousehold(long householdId) {
    return em
        .createQuery(
            "select e from ShareEntity e where e.householdId=:id order by e.id", ShareEntity.class)
        .setParameter("id", householdId)
        .getResultList()
        .stream()
        .map(this::map)
        .toList();
  }

  private Share map(ShareEntity e) {
    return new Share(e.id, e.householdId, e.expenseId, e.memberId, e.cents);
  }

  public void delete(long id) {
    var entity = em.find(ShareEntity.class, id);
    if (entity != null) {
      em.remove(entity);
      em.flush();
    }
  }
}
