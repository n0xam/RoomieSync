package org.example.roomiesync.absence.application.service;

import java.time.LocalDate;
import java.util.*;
import org.example.roomiesync.absence.application.port.AbsenceStore;
import org.example.roomiesync.absence.domain.model.Absence;
import org.example.roomiesync.household.application.port.MemberDirectory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AbsenceService
    implements org.example.roomiesync.absence.application.port.AbsenceDirectory {
  private final AbsenceStore store;
  private final MemberDirectory households;

  public AbsenceService(AbsenceStore store, MemberDirectory households) {
    this.store = store;
    this.households = households;
  }

  public List<Absence> list(long group) {
    households.lockGroup(group);
    return store.inHousehold(group);
  }

  public boolean away(long group, long member, LocalDate date) {
    return list(group).stream()
        .anyMatch(
            a ->
                a.memberId() == member
                    && !date.isBefore(a.startDate())
                    && !date.isAfter(a.endDate()));
  }

  public void add(long group, long member, LocalDate start, LocalDate end) {
    edit(group, 0, member, start, end);
  }

  public void edit(long group, long id, long member, LocalDate start, LocalDate end) {
    if (id != 0 && list(group).stream().noneMatch(a -> a.id() == id))
      throw new IllegalArgumentException("Išvykimas nerastas");
    households.member(group, member);
    if (start == null || end == null || start.isAfter(end))
      throw new IllegalArgumentException("Netinkamas išvykimo laikotarpis");
    if (list(group).stream()
        .anyMatch(
            a ->
                a.id() != id
                    && a.memberId() == member
                    && !end.isBefore(a.startDate())
                    && !start.isAfter(a.endDate())))
      throw new IllegalArgumentException("Išvykimo laikotarpiai persidengia");
    store.save(new Absence(id, group, member, start, end));
  }

  public void delete(long group, long id) {
    if (list(group).stream().noneMatch(a -> a.id() == id))
      throw new IllegalArgumentException("Išvykimas nerastas");
    store.delete(id);
  }
}
