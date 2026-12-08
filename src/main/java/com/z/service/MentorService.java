package com.z.service;

import com.z.ai.parser.AiResponseParser;
import com.z.ai.prompt.MentorPrompt;
import com.z.ai.provider.LlmProvider;
import com.z.dto.AiResponse;
import com.z.dto.SessionDto.AnalyzeRequest;
import com.z.dto.SessionDto.ChatResult;
import com.z.dto.SessionDto.MessageRequest;
import com.z.entity.*;
import com.z.enums.MistakeCategory;
import com.z.enums.Mode;
import com.z.mapper.Views;
import com.z.repository.AiMessageRepository;
import com.z.repository.AttemptRepository;
import com.z.repository.MistakeRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Runs one mentoring turn: persist the student's message (and code as an attempt), call the model
 * outside any DB transaction, then persist the structured reply and every detected mistake.
 */
@Service
public class MentorService {
  private static final int HISTORY_TURNS = 8;
  private final LlmProvider llm;
  private final AiResponseParser parser;
  private final SessionService sessions;
  private final AiMessageRepository messages;
  private final MistakeRepository mistakes;
  private final AttemptRepository attempts;
  private final AiUsageService usage;
  private final RateLimiter limiter;
  private final RevisionService revision;
  private final TransactionTemplate tx;

  public MentorService(LlmProvider llm, AiResponseParser parser, SessionService sessions, AiMessageRepository messages,
                       MistakeRepository mistakes, AttemptRepository attempts, AiUsageService usage, RateLimiter limiter,
                       RevisionService revision, TransactionTemplate tx) {
    this.llm = llm; this.parser = parser; this.sessions = sessions; this.messages = messages; this.mistakes = mistakes;
    this.attempts = attempts; this.usage = usage; this.limiter = limiter; this.revision = revision; this.tx = tx;
  }

  private record Prepared(ProblemSession session, AiMessage userMsg, Attempt attempt, List<LlmProvider.Msg> prompt) {}

  public ChatResult reply(UUID userId, UUID sessionId, MessageRequest req) {
    limiter.check(userId.toString());
    usage.checkQuota(userId);

    Prepared p = tx.execute(st -> prepare(userId, sessionId, req));
    LlmProvider.Completion c = llm.complete(MentorPrompt.SYSTEM, p.prompt());
    AiResponse parsed = parser.parse(c.text());

    return tx.execute(st -> {
      usage.record(userId, sessionId, c);
      AiMessage a = new AiMessage();
      a.setSessionId(sessionId);
      a.setAttemptId(p.attempt() == null ? null : p.attempt().getId());
      a.setRole("assistant");
      a.setMode(req.mode());
      a.setResponseType(parsed.responseType());
      a.setContent(parsed.message());
      a.setAnalysis(parsed);
      messages.save(a);
      for (AiResponse.Mistake m : parsed.mistakes()) {
        MistakeRecord r = new MistakeRecord();
        r.setUserId(userId);
        r.setSessionId(sessionId);
        r.setAttemptId(a.getAttemptId());
        r.setMessageId(a.getId());
        r.setCategory(switch (m.category()) {
          case PATTERN_IDENTIFICATION_ERROR, EDGE_CASE_ERROR, COMPLEXITY_ERROR -> MistakeCategory.LOGIC_ERROR;
          default -> m.category();
        });
        r.setDescription(m.description());
        r.setEvidence(m.evidence());
        r.setConfidence(BigDecimal.valueOf(m.confidence()).setScale(2, RoundingMode.HALF_UP));
        mistakes.save(r);
        break;
      }
      // Any AI-assisted question becomes eligible for independent revision later.
      revision.ensureItem(userId, p.session().getProblem().getId());
      return new ChatResult(Views.message(p.userMsg()), Views.message(a), Views.attempt(p.attempt()));
    });
  }

  public ChatResult analyze(UUID userId, UUID sessionId, AnalyzeRequest req) {
    String msg = req.mode() == Mode.OPTIMIZE
        ? "Is my solution optimal? What are its time and space complexity?"
        : "My code gives a wrong answer. What's wrong?";
    Mode mode = req.mode() == Mode.OPTIMIZE ? Mode.OPTIMIZE : Mode.DEBUG;
    return reply(userId, sessionId, new MessageRequest(mode, msg, req.code()));
  }

  private Prepared prepare(UUID userId, UUID sessionId, MessageRequest req) {
    ProblemSession s = sessions.owned(userId, sessionId);
    Attempt attempt = req.code() != null && !req.code().isBlank()
        ? sessions.saveAttempt(s, req.code())
        : attempts.findFirstBySessionIdOrderByCreatedAtDesc(sessionId).orElse(null);

    List<AiMessage> recent = new ArrayList<>(messages.findBySessionIdOrderByCreatedAtDesc(sessionId, PageRequest.of(0, HISTORY_TURNS)));
    Collections.reverse(recent);

    AiMessage u = new AiMessage();
    u.setSessionId(sessionId);
    u.setAttemptId(attempt == null ? null : attempt.getId());
    u.setRole("user");
    u.setMode(req.mode());
    u.setContent(req.message());
    messages.save(u);

    Problem pr = s.getProblem();
    String lang = s.getLanguage() == null ? "java" : s.getLanguage();
    String context = "MODE: " + req.mode() + "\nDEFAULT PROGRAMMING LANGUAGE: " + lang.toUpperCase()
        + "\nPROBLEM: " + pr.getTitle()
        + (pr.getDifficulty() == null ? "" : " (" + pr.getDifficulty() + ")") + "\n" + pr.getDescription()
        + (pr.getPattern() == null ? "" : "\nKNOWN PATTERN: " + pr.getPattern())
        + (attempt == null ? "" : "\nSTUDENT CODE (" + attempt.getLanguage() + "):\n" + attempt.getCode());
    List<LlmProvider.Msg> prompt = new ArrayList<>();
    prompt.add(new LlmProvider.Msg("user", context));
    recent.forEach(m -> prompt.add(new LlmProvider.Msg(m.getRole(), historyContent(m))));
    prompt.add(new LlmProvider.Msg("user", "[" + req.mode() + "] [DEFAULT LANGUAGE: " + lang.toUpperCase() + "] " + req.message()));
    return new Prepared(s, u, attempt, prompt);
  }

  private static String historyContent(AiMessage m) {
    AiResponse a = m.getAnalysis();
    if (a == null) return m.getContent();
    // Preserve prior Socratic questions/options; message alone loses what the student answered.
    return m.getContent()
        + (a.question() == null ? "" : "\nQUESTION: " + a.question())
        + (a.options() == null || a.options().isEmpty() ? "" : "\nOPTIONS: " + String.join(" | ", a.options()))
        + (a.nextStep() == null ? "" : "\nNEXT STEP: " + a.nextStep());
  }
}
