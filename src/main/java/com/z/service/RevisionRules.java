package com.z.service;

import java.time.Duration;
import java.time.Instant;

/** Pure two-success rule helpers so they can be unit-tested without a database. */
public final class RevisionRules {
  private RevisionRules() {}

  /**
   * An attempt counts as a separate successful revision only if the student reported Accepted and it is
   * at least {@code minGap} after the previous counted success (so a re-submission can't count twice).
   */
  public static boolean countsAsSuccess(boolean accepted, Instant lastSuccessAt, Instant now, Duration minGap) {
    if (!accepted) return false;
    return lastSuccessAt == null || !Duration.between(lastSuccessAt, now).minus(minGap).isNegative();
  }
}
