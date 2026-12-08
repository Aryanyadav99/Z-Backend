package com.z.entity;

import com.z.dto.AiResponse;
import com.z.enums.Mode;
import com.z.enums.ResponseType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

@Entity @Table(name = "ai_messages") @Getter @Setter @NoArgsConstructor
public class AiMessage extends BaseEntity {
  private UUID sessionId;
  private UUID attemptId;
  private String role;
  @Enumerated(EnumType.STRING) private Mode mode;
  @Enumerated(EnumType.STRING) private ResponseType responseType;
  private String content;
  /** Structured AI analysis snapshot; null for student messages. */
  @JdbcTypeCode(SqlTypes.JSON) private AiResponse analysis;
}
