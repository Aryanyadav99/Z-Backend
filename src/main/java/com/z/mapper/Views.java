package com.z.mapper;

import com.z.dto.AuthDto.UserView;
import com.z.dto.ProblemDto.ProblemView;
import com.z.dto.SessionDto.*;
import com.z.entity.*;

/** Entity -> API view mapping. Entities are never returned from controllers. */
public final class Views {
  private Views() {}
  public static UserView user(User u) { return new UserView(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole(), u.getCreatedAt()); }
  public static ProblemView problem(Problem p) {
    return new ProblemView(p.getId(), p.getTitle(), p.getDescription(), p.getUrl(), p.getDifficulty(), p.getPattern(), p.getCreatedAt(), p.getUpdatedAt());
  }
  public static SessionSummary session(ProblemSession s) {
    return new SessionSummary(s.getId(), problem(s.getProblem()), s.getLanguage(), s.getStatus(), s.getCreatedAt(), s.getUpdatedAt());
  }
  public static MessageView message(AiMessage m) {
    return new MessageView(m.getId(), m.getRole(), m.getMode(), m.getResponseType(), m.getContent(), m.getAnalysis(), m.getAttemptId(), m.getCreatedAt());
  }
  public static AttemptView attempt(Attempt a) { return a == null ? null : new AttemptView(a.getId(), a.getLanguage(), a.getCode(), a.getCreatedAt()); }
  public static MistakeView mistake(MistakeRecord m) {
    return new MistakeView(m.getId(), m.getCategory(), m.getDescription(), m.getEvidence(), m.getConfidence(), m.getAttemptId(), m.getCreatedAt());
  }
}
