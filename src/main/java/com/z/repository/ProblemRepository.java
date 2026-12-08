package com.z.repository;

import com.z.entity.Problem;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProblemRepository extends JpaRepository<Problem, UUID> {
  Optional<Problem> findByIdAndUserId(UUID id, UUID userId);
  Page<Problem> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable p);
}
