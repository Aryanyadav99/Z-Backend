package com.z.controller;

import com.z.config.AiProperties;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

/** Admin-only (see SecurityConfig). Shows AI configuration without ever exposing keys. */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
  private final AiProperties ai;
  public AdminController(AiProperties ai) { this.ai = ai; }

  @GetMapping("/ai-config")
  public Map<String, Object> aiConfig() {
    return Map.of("provider", ai.provider(), "model", ai.model(), "customBaseUrl", ai.baseUrl() != null && !ai.baseUrl().isBlank(),
        "maxTokens", ai.maxTokens(), "requestsPerMinute", ai.requestsPerMinute(), "dailyQuota", ai.dailyQuota(),
        "keyConfigured", ai.keyConfigured());
  }
}
