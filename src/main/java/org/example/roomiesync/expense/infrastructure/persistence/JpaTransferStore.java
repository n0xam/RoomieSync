package org.example.roomiesync.expense.infrastructure.persistence;

import jakarta.persistence.EntityManager;
import java.util.*;
import org.example.roomiesync.expense.application.port.TransferStore;
import org.example.roomiesync.expense.domain.model.Transfer;
import org.springframework.stereotype.Repository;

@Repository
public class JpaTransferStore implements TransferStore {
  private final EntityManager em;

  public JpaTransferStore(EntityManager em) {
    this.em = em;
  }

  public Transfer save(Transfer v) {
    TransferEntity e = v.id() == 0 ? new TransferEntity() : em.find(TransferEntity.class, v.id());
    if (e == null) throw new IllegalArgumentException("Įrašas nerastas");
    e.householdId = v.householdId();
    e.fromId = v.fromId();
    e.toId = v.toId();
    e.date = v.date();
    e.cents = v.cents();
    e.requestKey = v.requestKey();
    if (v.id() == 0) em.persist(e);
    return map(e);
  }

  public Optional<Transfer> find(long id) {
    return Optional.ofNullable(em.find(TransferEntity.class, id)).map(this::map);
  }

  public List<Transfer> inHousehold(long householdId) {
    return em
        .createQuery(
            "select e from TransferEntity e where e.householdId=:id order by e.id",
            TransferEntity.class)
        .setParameter("id", householdId)
        .getResultList()
        .stream()
        .map(this::map)
        .toList();
  }

  private Transfer map(TransferEntity e) {
    return new Transfer(e.id, e.householdId, e.fromId, e.toId, e.date, e.cents, e.requestKey);
  }

  public void delete(long id) {
    var entity = em.find(TransferEntity.class, id);
    if (entity != null) {
      em.remove(entity);
      em.flush();
    }
  }
}
