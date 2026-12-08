package com.z.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.z.ai.prompt.ProblemIngestionPrompt;
import com.z.ai.provider.LlmProvider;
import com.z.enums.Difficulty;
import com.z.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/** One bounded AI call, outside a database transaction, before any session/problem is saved. */
@Service
public class ProblemIngestionService {
  private static final Set<String> PATTERNS = Set.of("Arrays", "Strings", "Two Pointers", "Sliding Window",
      "Binary Search", "Linked List", "Stack", "Queue", "Heap / Priority Queue", "Greedy",
      "Dynamic Programming", "Backtracking", "Graphs", "Trees", "Tries", "Intervals",
      "Monotonic Stack", "Bit Manipulation", "Math", "Sorting");
  private final LlmProvider llm;
  private final ObjectMapper json;
  private final AiUsageService usage;
  private final RateLimiter limiter;

  public record Metadata(String title, String pattern, Difficulty difficulty) {}

  public ProblemIngestionService(LlmProvider llm, ObjectMapper json, AiUsageService usage, RateLimiter limiter) {
    this.llm = llm; this.json = json; this.usage = usage; this.limiter = limiter;
  }

  public Metadata validate(UUID userId, String description) {
    if (description == null || description.isBlank() || description.length() > 20000)
      throw invalid();
    limiter.check(userId.toString());
    usage.checkQuota(userId);
    var completion = llm.complete(ProblemIngestionPrompt.SYSTEM,
        List.of(new LlmProvider.Msg("user", description.strip())));
    // Rejected or malformed responses still consumed provider tokens; record them independently.
    usage.record(userId, null, completion);
    return parse(completion.text());
  }

  Metadata parse(String raw) {
    try {
      if (raw == null) throw new IllegalArgumentException();
      String text = raw.strip();
      if (text.startsWith("```json") && text.endsWith("```")) text = text.substring(7, text.length() - 3).strip();
      else if (text.startsWith("```") && text.endsWith("```")) text = text.substring(3, text.length() - 3).strip();
      // Reject trailing prose or multiple JSON objects rather than silently trusting the first.
      JsonNode root;
      try (var parser = json.createParser(text)) {
        root = json.readTree(parser);
        if (parser.nextToken() != null) throw new IllegalArgumentException();
      }
      if (root == null || !root.isObject() || !root.path("isValidDsaProblem").isBoolean())
        throw new IllegalArgumentException();
      if (!root.path("isValidDsaProblem").booleanValue()) throw invalid();
      String title = requiredText(root, "canonicalTitle");
      String pattern = requiredText(root, "dominatingPattern");
      Difficulty difficulty = Difficulty.valueOf(requiredText(root, "difficulty"));
      if (title.length() > 300 || !PATTERNS.contains(pattern)) throw new IllegalArgumentException();
      return new Metadata(title, pattern, difficulty);
    } catch (ApiException e) {
      throw e;
    } catch (Exception e) {
      throw new ApiException(HttpStatus.BAD_GATEWAY,
          "Z couldn't reliably identify this problem. Please try again; no problem was saved.");
    }
  }

  private static String requiredText(JsonNode root, String field) {
    JsonNode node = root.path(field);
    if (!node.isTextual() || node.textValue().isBlank()) throw new IllegalArgumentException();
    return node.textValue().strip();
  }

  private static ApiException invalid() {
    return new ApiException(HttpStatus.BAD_REQUEST,
        "This doesn't look like a complete DSA problem. Paste the problem statement with its input and expected output.");
  }
}