package com.z.dto;

import com.z.enums.MistakeCategory;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ReportDto {
  private ReportDto() {}
  /** How confident we are that a pattern is a real weakness; small samples never become WEAKNESS. */
  public enum Assessment { NO_ISSUES, INSUFFICIENT_DATA, WATCH, WEAKNESS }

  public record CategoryCount(MistakeCategory category, long count) {}
  public record PatternSummary(String pattern, long problems, long sessions, long attempts, long mistakes,
                               List<CategoryCount> byCategory, double avgConfidence, Assessment assessment,
                               boolean improving) {}
  public record RepeatedMistake(String pattern, MistakeCategory category, long occurrences, long problems) {}
  public record WeekPoint(LocalDate weekStart, long sessions, long mistakes) {}
  public record Overview(long totalProblems, long totalSessions, long totalAttempts, long totalMistakes,
                         List<CategoryCount> byCategory, MistakeCategory mostFrequentCategory,
                         List<String> problematicPatterns, List<String> improvingPatterns,
                         List<RepeatedMistake> repeatedLogic, List<RepeatedMistake> repeatedImplementation,
                         long patternIdentificationIssues, long complexityIssues, List<WeekPoint> trend) {}
  public record MistakeEntry(UUID id, MistakeCategory category, String description, double confidence,
                             String problemTitle, String pattern, UUID sessionId, Instant createdAt) {}
  public record PatternDetail(PatternSummary summary, List<MistakeEntry> recentMistakes) {}
}
