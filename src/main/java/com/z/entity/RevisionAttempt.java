package com.z.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity @Table(name = "revision_attempts") @Getter @Setter @NoArgsConstructor
public class RevisionAttempt extends BaseEntity {
  private UUID itemId;
  private UUID userId;
  private String language;
  private String code;
  private boolean accepted;
  /** Whether this attempt was counted as a separate successful revision. */
  private boolean counted;
}
