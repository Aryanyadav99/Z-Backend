package com.z.service;

import com.z.config.AiProperties;
import com.z.exception.RateLimitedException;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Per-user sliding one-minute window for AI endpoints. */
@Component
public class RateLimiter {
  private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();
  private final int limit;
  public RateLimiter(AiProperties p) { this.limit = p.requestsPerMinute(); }
  public void check(String key) {
    long now = System.currentTimeMillis();
    Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
    synchronized (q) {
      while (!q.isEmpty() && now - q.peekFirst() > 60_000) q.pollFirst();
      if (q.size() >= limit) throw new RateLimitedException();
      q.addLast(now);
    }
  }
}
