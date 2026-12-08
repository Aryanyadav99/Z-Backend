package com.z.entity;

import com.z.enums.SessionStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity @Table(name = "problem_sessions") @Getter @Setter @NoArgsConstructor
public class ProblemSession extends BaseEntity {
  private UUID userId;
  @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "problem_id") private Problem problem;
  private String language;
  @Enumerated(EnumType.STRING) private SessionStatus status = SessionStatus.OPEN;
}
