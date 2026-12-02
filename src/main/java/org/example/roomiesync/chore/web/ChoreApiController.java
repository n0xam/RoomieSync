package org.example.roomiesync.chore.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.example.roomiesync.chore.application.dto.RepeatedWork;
import org.example.roomiesync.chore.application.service.ChoreService;
import org.example.roomiesync.household.application.port.MemberDirectory;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/groups/{groupId}/chores")
public class ChoreApiController {
  private final ChoreService chores;
  private final MemberDirectory households;

  public ChoreApiController(ChoreService chores, MemberDirectory households) {
    this.chores = chores;
    this.households = households;
  }

  @PostMapping("/preview")
  PreviewResponse preview(
      @PathVariable long groupId, @Valid @RequestBody PreviewRequest request) {
    var selected =
        request.works().stream()
            .map(work -> new RepeatedWork(work.choreId(), work.count()))
            .toList();
    var requested = chores.expand(request.start(), request.end(), selected);
    var nicknames = households.nicknames(groupId);
    var names =
        households.members(groupId).stream()
            .collect(
                java.util.stream.Collectors.toMap(
                    member -> member.id(),
                    member ->
                        nicknames.getOrDefault(
                            member.id(),
                            member.name() + (member.archived() ? " (archyvuotas)" : ""))));
    var assignments =
        chores.preview(groupId, request.start(), request.end(), requested).stream()
            .map(
                task ->
                    new AssignmentResponse(
                        task.choreId(),
                        task.title(),
                        task.points(),
                        task.dueDate(),
                        task.memberId(),
                        task.memberId() == null
                            ? "Nepriskirta"
                            : names.getOrDefault(task.memberId(), "Nežinomas narys"),
                        task.reason()))
            .toList();
    return new PreviewResponse(
        request.start(), request.end(), households.heavyWorkThreshold(groupId), assignments);
  }

  public record PreviewRequest(
      @NotNull LocalDate start,
      @NotNull LocalDate end,
      @NotEmpty @Size(max = 1000) List<@Valid WorkSelection> works) {}

  public record WorkSelection(@Positive long choreId, @Min(1) @Max(366) int count) {}

  public record PreviewResponse(
      LocalDate start,
      LocalDate end,
      int heavyWorkThreshold,
      List<AssignmentResponse> assignments) {}

  public record AssignmentResponse(
      long choreId,
      String title,
      int points,
      LocalDate dueDate,
      Long memberId,
      String memberName,
      String reason) {}
}
