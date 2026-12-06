package com.z.ai.provider;

import java.util.List;

/** Swap OpenAI/Claude/any OpenAI-compatible endpoint without touching business logic. */
public interface LlmProvider {
  record Msg(String role, String content) {}
  record Completion(String text, int inputTokens, int outputTokens) {}
  Completion complete(String system, List<Msg> messages);
}
