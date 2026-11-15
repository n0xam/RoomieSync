package org.example.roomiesync.household.infrastructure.persistence;

import jakarta.persistence.EntityManager;
import java.util.*;
import org.example.roomiesync.household.application.port.MemberStore;
import org.example.roomiesync.household.domain.model.Member;
import org.springframework.stereotype.Repository;

@Repository
public class JpaMemberStore implements MemberStore {
  private final EntityManager em;

  public JpaMemberStore(EntityManager em) {
    this.em = em;
  }

  public Member save(Member v) {
    MemberEntity e = v.id() == 0 ? new MemberEntity() : em.find(MemberEntity.class, v.id());
    if (e == null) throw new IllegalArgumentException("Įrašas nerastas");
    e.householdId = v.householdId();
    e.name = v.name();
    e.archived = v.archived();
    if (v.id() == 0) em.persist(e);
    return map(e);
  }

  public Optional<Member> find(long id) {
    return Optional.ofNullable(em.find(MemberEntity.class, id)).map(this::map);
  }

  public List<Member> inHousehold(long householdId) {
    return em
        .createQuery(
            "select e from MemberEntity e where e.householdId=:id order by e.id",
            MemberEntity.class)
        .setParameter("id", householdId)
        .getResultList()
        .stream()
        .map(this::map)
        .toList();
  }

  private Member map(MemberEntity e) {
    return new Member(e.id, e.householdId, e.name, e.archived);
  }
}
