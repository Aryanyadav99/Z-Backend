package com.z.service;

import java.util.*;

/**
 * Picks today's revision questions: weighted random (Efraimidis–Spirakis) where questions the student
 * struggled with weigh more. Seeded per user+day so the list is stable for the day. No AI involved.
 */
public final class RevisionSelector {
  private RevisionSelector() {}

  /** @param recentlySeen attempted yesterday — pushed behind other eligible questions to avoid repetition. */
  public record Candidate(UUID id, int struggle, boolean recentlySeen) {}

  public static int struggleScore(long logic, long impl, long patternId, long hints, long failedRevisions) {
    return (int) Math.min(50, 3 * logic + 2 * impl + 3 * patternId + hints + 2 * failedRevisions);
  }

  public static List<UUID> select(List<Candidate> candidates, int n, long seed) {
    List<Candidate> sorted = new ArrayList<>(candidates);
    sorted.sort(Comparator.comparing(Candidate::id));
    Random rnd = new Random(seed);
    record Keyed(Candidate c, double key) {}
    List<Keyed> keyed = new ArrayList<>();
    for (Candidate c : sorted) keyed.add(new Keyed(c, Math.pow(rnd.nextDouble(), 1.0 / (1 + Math.max(0, c.struggle())))));
    keyed.sort(Comparator.comparing((Keyed k) -> k.c().recentlySeen()).thenComparing(Keyed::key, Comparator.reverseOrder()));
    return keyed.stream().limit(Math.max(0, n)).map(k -> k.c().id()).toList();
  }
}
