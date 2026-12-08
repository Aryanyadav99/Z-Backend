package com.z.entity;

import com.z.enums.MistakeCategory;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Entity @Table(name = "mistake_records") @Getter @Setter @NoArgsConstructor
public class MistakeRecord extends BaseEntity {
  private UUID userId;
  private UUID sessionId;
  private UUID attemptId;
  private UUID messageId;
  @Enumerated(EnumType.STRING) private MistakeCategory category;
  private String description;
  private String evidence;
  private BigDecimal confidence;
}
