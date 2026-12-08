package com.z.repository;

import com.z.entity.ProblemSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface SessionRepository extends JpaRepository<ProblemSession, UUID> {
  @EntityGraph(attributePaths = "problem")
  Optional<ProblemSession> findByIdAndUserId(UUID id, UUID userId);
  @EntityGraph(attributePaths = "problem")
  Page<ProblemSession> findByUserIdOrderByUpdatedAtDesc(UUID userId, Pageable p);
  Page<ProblemSession> findByUserIdAndUpdatedAtAfterOrderByUpdatedAtDesc(UUID userId, Instant since, Pageable p);
}
