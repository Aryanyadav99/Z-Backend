package com.z.service;

import com.z.ai.provider.LlmProvider.Completion;
import com.z.config.AiProperties;
import com.z.entity.AiUsageRecord;
import com.z.exception.ApiException;
import com.z.repository.AiUsageRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

/** Per-user AI usage tracking and daily quota so the app can run on limited AI credits. */
@Service
public class AiUsageService {
  private final AiUsageRepository repo;
  private final AiProperties props;
  private final Clock clock;
  public AiUsageService(AiUsageRepository repo, AiProperties props, Clock clock) { this.repo = repo; this.props = props; this.clock = clock; }

  public int dailyQuota() { return props.dailyQuota(); }

  public long usedToday(UUID userId) {
    Instant start = LocalDate.now(clock).atStartOfDay(ZoneOffset.UTC).toInstant();
    return repo.countByUserIdAndCreatedAtGreaterThanEqual(userId, start);
  }

  public void checkQuota(UUID userId) {
    if (usedToday(userId) >= props.dailyQuota())
      throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "You've used today's " + props.dailyQuota() + " AI replies. Come back tomorrow.");
  }

  public void record(UUID userId, UUID sessionId, Completion c) {
    AiUsageRecord r = new AiUsageRecord();
    r.setUserId(userId);
    r.setSessionId(sessionId);
    r.setProvider(props.provider());
    r.setModel(props.model());
    r.setInputTokens(c.inputTokens());
    r.setOutputTokens(c.outputTokens());
    repo.save(r);
  }
}
