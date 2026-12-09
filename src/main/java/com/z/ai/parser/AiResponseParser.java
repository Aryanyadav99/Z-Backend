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
    if (raw == null) return fallback("");
    int s = raw.indexOf('{'), e = raw.lastIndexOf('}');
    if (s < 0 || e <= s) return plain(raw);
    try {
      AiResponse r = json.readValue(raw.substring(s, e + 1), AiResponse.class);
      if (r.message() == null || r.message().isBlank()) return fallback(raw);
      List<AiResponse.Mistake> mistakes = r.mistakes() == null ? List.of() : r.mistakes().stream()
              .filter(m -> m != null && m.category() != null && m.description() != null && !m.description().isBlank())
              .map(m -> new AiResponse.Mistake(m.category(), m.description(), m.evidence(),
                      Double.isFinite(m.confidence()) ? Math.max(0, Math.min(1, m.confidence())) : 0))
              .limit(1)
              .toList();
      List<String> options = r.options() == null ? null : r.options().stream().filter(o -> o != null && !o.isBlank()).limit(6).toList();
      return new AiResponse(r.responseType() == null ? ResponseType.EXPLANATION : r.responseType(),
              r.message(), r.question(), options, r.correctPattern(), mistakes, r.complexity(),
              r.isOptimal(), r.nextStep(), r.problemTitle(), r.problemPattern(), r.problemDifficulty());
    } catch (Exception ex) {
      return fallback(raw);
    }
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