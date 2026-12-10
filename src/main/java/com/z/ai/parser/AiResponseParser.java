package com.z.ai.parser;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.z.dto.AiResponse;
import com.z.enums.ResponseType;
import java.util.List;
import org.springframework.stereotype.Component;

/** Never trusts model output: extracts JSON, validates, clamps, and falls back safely. */
@Component
public class AiResponseParser {
  private final ObjectMapper json = new ObjectMapper()
          .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
          .configure(DeserializationFeature.READ_UNKNOWN_ENUM_VALUES_AS_NULL, true);

  public AiResponse parse(String raw) {
    if (raw == null || raw.isBlank()) return fallback("");
    String t = raw.strip();
    // Strip a ```json fence if the model wrapped its JSON.
    if (t.startsWith("```")) t = t.replaceFirst("^```[a-zA-Z]*\\s*", "").replaceFirst("\\s*```$", "").strip();
    String candidate = extractJsonObject(t);
    if (candidate == null) return plain(raw);
    try {
      AiResponse r = json.readValue(candidate, AiResponse.class);
      if (blank(r.message())) return plain(raw);
      List<AiResponse.Mistake> mistakes = r.mistakes() == null ? List.of() : r.mistakes().stream()
              .filter(m -> m != null && m.category() != null && m.description() != null && !m.description().isBlank())
              .map(m -> new AiResponse.Mistake(m.category(), m.description(), m.evidence(),
                      Double.isFinite(m.confidence()) ? Math.max(0, Math.min(1, m.confidence())) : 0))
              .limit(1)
              .toList();
      List<String> options = r.options() == null ? null : r.options().stream().filter(o -> !blank(o)).limit(6).toList();
      return new AiResponse(r.responseType() == null ? ResponseType.EXPLANATION : r.responseType(),
              r.message(), clean(r.question()), options == null || options.isEmpty() ? null : options,
              clean(r.correctPattern()), mistakes, r.complexity(),
              r.isOptimal(), clean(r.nextStep()), clean(r.problemTitle()), clean(r.problemPattern()), clean(r.problemDifficulty()));
    } catch (Exception ex) {
      return plain(raw);
    }
  }

  /** Typed CHAT answers are plain markdown; never parse them as JSON. */
  public AiResponse plainText(String raw) { return raw == null || raw.isBlank() ? fallback("") : plain(raw); }

  private static boolean blank(String v) { return v == null || v.isBlank() || v.strip().equalsIgnoreCase("null"); }
  private static String clean(String v) { return blank(v) ? null : v; }

  private static String extractJsonObject(String text) {
    if (text.startsWith("{") && text.endsWith("}")) return text;
    int start = text.indexOf('{');
    if (start < 0) return null;
    int depth = 0;
    boolean inString = false;
    boolean escaped = false;
    for (int i = start; i < text.length(); i++) {
      char c = text.charAt(i);
      if (inString) {
        if (escaped) escaped = false;
        else if (c == '\\') escaped = true;
        else if (c == '"') inString = false;
        continue;
      }
      if (c == '"') {
        inString = true;
        continue;
      }
      if (c == '{') depth++;
      else if (c == '}') {
        depth--;
        if (depth == 0) return text.substring(start, i + 1);
      }
    }
    return null;
  }

  /** Plain-text answer (e.g. after a JSON-mode retry): show it as-is instead of a generic error. */
  private AiResponse plain(String raw) {
    if (raw.isBlank()) return fallback(raw);
    return new AiResponse(ResponseType.EXPLANATION, raw.strip(), null, null, null, List.of(), null, null, null, null, null, null);
  }

  private AiResponse fallback(String raw) {
    String text = "I couldn't form a reliable answer. Please try again.";
    return new AiResponse(ResponseType.EXPLANATION, text, null, null, null, List.of(), null, null, null, null, null, null);
  }
}