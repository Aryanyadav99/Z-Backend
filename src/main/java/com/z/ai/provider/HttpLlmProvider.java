package com.z.ai.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.z.config.AiProperties;
import com.z.exception.AiUnavailableException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class HttpLlmProvider implements LlmProvider {
  private final AiProperties props;
  private final ObjectMapper json;
  private final HttpClient http;

  public HttpLlmProvider(AiProperties props, ObjectMapper json) {
    this.props = props; this.json = json;
    this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
  }

  private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(HttpLlmProvider.class);

  @Override public Completion complete(String system, List<Msg> messages) {
    if (!props.keyConfigured()) throw new AiUnavailableException("AI is not configured on the server yet");
    try {
      return send(system, messages, true);
    } catch (JsonModeRejected e) {
      // Some OpenAI-compatible providers reject response_format=json_object; retry once without it.
      log.warn("AI JSON mode rejected, retrying without response_format: {}", e.getMessage());
      return send(system, messages, false);
    }
  }

  @Override public Completion complete(String system, List<Msg> messages, boolean jsonMode) {
    if (jsonMode) return complete(system, messages);
    if (!props.keyConfigured()) throw new AiUnavailableException("AI is not configured on the server yet");
    return send(system, messages, false);
  }

  private static final class JsonModeRejected extends RuntimeException {
    JsonModeRejected(String m) { super(m); }
  }

  private Completion send(String system, List<Msg> messages, boolean jsonMode) {
    try {
      boolean claude = props.isAnthropic();
      Map<String, Object> body = new LinkedHashMap<>();
      body.put("model", props.model());
      body.put("max_tokens", props.maxTokens());
      List<Map<String, String>> msgs = new ArrayList<>();
      if (claude) body.put("system", system); else msgs.add(Map.of("role", "system", "content", system));
      messages.forEach(m -> msgs.add(Map.of("role", m.role(), "content", m.content())));
      body.put("messages", msgs);
      if (!claude && jsonMode) body.put("response_format", Map.of("type", "json_object"));

      String base = props.baseUrl() == null || props.baseUrl().isBlank()
              ? (claude ? "https://api.anthropic.com/v1" : "https://api.openai.com/v1") : props.baseUrl().replaceAll("/+$", "");
      HttpRequest.Builder req = HttpRequest.newBuilder()
              .timeout(Duration.ofSeconds(props.timeoutSeconds()))
              .header("Content-Type", "application/json")
              .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
      if (claude) req.uri(URI.create(base + "/messages"))
              .header("x-api-key", props.anthropicKey()).header("anthropic-version", "2023-06-01");
      else req.uri(URI.create(base + "/chat/completions"))
              .header("Authorization", "Bearer " + props.openaiKey());

      HttpResponse<String> res = http.send(req.build(), HttpResponse.BodyHandlers.ofString());
      if (res.statusCode() == 429) throw new AiUnavailableException("The AI provider is rate limiting requests. Try again shortly.");
      if (jsonMode && !claude && jsonModeRejectedByProvider(res.statusCode(), res.body()))
        throw new JsonModeRejected(res.body().length() > 300 ? res.body().substring(0, 300) : res.body());
      if (res.statusCode() >= 400) log.warn("AI provider {} body: {}", res.statusCode(), res.body().length() > 300 ? res.body().substring(0, 300) : res.body());
      if (res.statusCode() >= 400) throw new AiUnavailableException("AI provider returned " + res.statusCode());
      JsonNode root = json.readTree(res.body());
      JsonNode usage = root.path("usage");
      String text = claude ? root.path("content").path(0).path("text").asText()
              : extractOpenAiText(root.path("choices").path(0).path("message").path("content"));
      int in = claude ? usage.path("input_tokens").asInt() : usage.path("prompt_tokens").asInt();
      int out = claude ? usage.path("output_tokens").asInt() : usage.path("completion_tokens").asInt();
      return new Completion(text, in, out);
    } catch (AiUnavailableException | JsonModeRejected e) { throw e;
    } catch (Exception e) { throw new AiUnavailableException("AI provider is unreachable or timed out"); }
  }

  private static boolean jsonModeRejectedByProvider(int statusCode, String body) {
    if (!(statusCode == 400 || statusCode == 404 || statusCode == 415 || statusCode == 422)) return false;
    String b = body == null ? "" : body.toLowerCase(Locale.ROOT);
    return b.contains("response_format") || b.contains("json_object") || b.contains("json schema")
            || b.contains("unsupported") || b.contains("not supported");
  }

  private static String extractOpenAiText(JsonNode contentNode) {
    if (contentNode == null || contentNode.isMissingNode() || contentNode.isNull()) return "";
    if (contentNode.isTextual()) return contentNode.asText();
    if (contentNode.isArray()) {
      StringBuilder sb = new StringBuilder();
      for (JsonNode part : contentNode) {
        JsonNode t = part.path("text");
        if (t.isTextual() && !t.textValue().isBlank()) {
          if (!sb.isEmpty()) sb.append('\n');
          sb.append(t.textValue());
        }
      }
      return sb.toString();
    }
    return contentNode.asText("");
  }
}