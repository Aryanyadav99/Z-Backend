package com.z.dto;

import com.z.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

public final class SessionDto {
  private SessionDto() {}
  private static final String LANG = "java|cpp|python";

  /** Either reuse an existing problem (problemId) or create a new one (problem). */
  public record CreateSessionRequest(UUID problemId, @Valid ProblemDto.ProblemRequest problem,
                                     @NotBlank @Pattern(regexp = LANG) String language) {}
  public record UpdateSessionRequest(SessionStatus status, @Pattern(regexp = LANG) String language) {}
  public record MessageRequest(@NotNull Mode mode, @NotBlank @Size(max = 4000) String message, @Size(max = 30000) String code) {}
  public record AnalyzeRequest(@NotBlank @Size(max = 30000) String code, @NotNull Mode mode) {}
  public record AttemptRequest(@NotBlank @Size(max = 30000) String code) {}

  public record SessionSummary(UUID id, ProblemDto.ProblemView problem, String language, SessionStatus status,
                               Instant createdAt, Instant updatedAt) {}
  public record MessageView(UUID id, String role, Mode mode, ResponseType responseType, String content,
                            AiResponse analysis, UUID attemptId, Instant createdAt) {}
  public record AttemptView(UUID id, String language, String code, Instant createdAt) {}
  public record MistakeView(UUID id, MistakeCategory category, String description, String evidence,
                            BigDecimal confidence, UUID attemptId, Instant createdAt) {}
  public record SessionDetail(SessionSummary session, List<MessageView> messages, List<AttemptView> attempts,
                              List<MistakeView> mistakes) {}
  public record ChatResult(MessageView userMessage, MessageView reply, AttemptView attempt) {}
}
