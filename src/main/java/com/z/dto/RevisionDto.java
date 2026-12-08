package com.z.dto;

import com.z.enums.Difficulty;
import com.z.enums.RevisionStatus;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class RevisionDto {
  private RevisionDto() {}
  public record PreferenceRequest(@Min(1) @Max(20) int dailyCount) {}
  public record PreferenceView(int dailyCount) {}
  public record RevisionCard(UUID itemId, UUID problemId, String title, Difficulty difficulty, String pattern, String url,
                             int successCount, RevisionStatus status, Instant lastSuccessAt, boolean attemptedToday) {}
  public record TodayView(LocalDate date, int dailyCount, List<RevisionCard> items) {}
  public record SubmitRequest(@NotBlank @Pattern(regexp = "java|cpp|python") String language,
                              @NotBlank @Size(max = 30000) String code, @NotNull Boolean accepted) {}
  public record SubmitResult(UUID attemptId, boolean accepted, boolean counted, int successCount,
                             RevisionStatus status, String message) {}
  public record HistoryEntry(UUID attemptId, UUID itemId, String problemTitle, String pattern, String language,
                             boolean accepted, boolean counted, Instant createdAt) {}
  public record DayCount(LocalDate date, long attempts, long successes) {}
  public record ProgressView(int dailyCount, long notYetRevised, long doneOnce, long completed, long attemptsToday,
                             long successesToday, List<DayCount> last14Days) {}
}
