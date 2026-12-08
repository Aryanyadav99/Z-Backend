package com.z.service;

import com.z.dto.ReportDto.Assessment;

import java.util.List;

/** Confidence-aware report rules: small samples never get labelled as a weakness. */
public final class InsightRules {
  private InsightRules() {}
  public static final int MIN_PROBLEMS = 2;
  public static final int MIN_MISTAKES = 3;

  public static Assessment assess(long problems, long mistakes, double avgConfidence) {
    if (mistakes == 0) return Assessment.NO_ISSUES;
    if (problems < MIN_PROBLEMS || mistakes < MIN_MISTAKES) return Assessment.INSUFFICIENT_DATA;
    return mistakes >= problems && avgConfidence >= 0.6 ? Assessment.WEAKNESS : Assessment.WATCH;
  }

  /** Improving = at least 4 sessions and the recent half averages ≥30% fewer mistakes than the earlier half. */
  public static boolean improving(List<Long> mistakesPerSessionOldestFirst) {
    int n = mistakesPerSessionOldestFirst.size();
    if (n < 4) return false;
    double early = mistakesPerSessionOldestFirst.subList(0, n / 2).stream().mapToLong(Long::longValue).average().orElse(0);
    double recent = mistakesPerSessionOldestFirst.subList(n / 2, n).stream().mapToLong(Long::longValue).average().orElse(0);
    return early > 0 && recent <= early * 0.7;
  }
}
