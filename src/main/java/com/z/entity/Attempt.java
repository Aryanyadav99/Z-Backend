package com.z.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** One version of the student's code inside a session. */
@Entity @Table(name = "attempts") @Getter @Setter @NoArgsConstructor
public class Attempt extends BaseEntity {
  private UUID sessionId;
  private String language;
  private String code;
}
