package com.z.entity;

import com.z.enums.RevisionStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "revision_items") @Getter @Setter @NoArgsConstructor
public class RevisionItem extends BaseEntity {
  public static final int SUCCESSES_TO_COMPLETE = 2;

  private UUID userId;
  @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "problem_id") private Problem problem;
  private int successCount;
  @Enumerated(EnumType.STRING) private RevisionStatus status = RevisionStatus.ACTIVE;
  private Instant lastSuccessAt;

  /** Two-success rule: 1st success -> DONE_ONCE (stays listed), 2nd -> COMPLETED (removed). */
  public void recordSuccess(Instant at) {
    if (status == RevisionStatus.COMPLETED) throw new IllegalStateException("Already completed");
    successCount++;
    lastSuccessAt = at;
    status = successCount >= SUCCESSES_TO_COMPLETE ? RevisionStatus.COMPLETED : RevisionStatus.DONE_ONCE;
  }
}
