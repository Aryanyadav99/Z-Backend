package com.z.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity @Table(name = "ai_usage_records") @Getter @Setter @NoArgsConstructor
public class AiUsageRecord extends BaseEntity {
  private UUID userId;
  private UUID sessionId;
  private String provider;
  private String model;
  private int inputTokens;
  private int outputTokens;
}
