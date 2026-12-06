package com.z.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("z.ai")
public record AiProperties(String provider, String model, String baseUrl, int maxTokens, int timeoutSeconds,
                           String openaiKey, String anthropicKey, int requestsPerMinute, int dailyQuota) {
  public boolean isAnthropic() { return "anthropic".equalsIgnoreCase(provider); }
  public boolean keyConfigured() {
    String k = isAnthropic() ? anthropicKey : openaiKey;
    return k != null && !k.isBlank();
  }
}
