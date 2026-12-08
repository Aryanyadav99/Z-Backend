package com.z.repository;

import com.z.entity.Attempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttemptRepository extends JpaRepository<Attempt, UUID> {
  List<Attempt> findBySessionIdOrderByCreatedAtAsc(UUID sessionId);
  Optional<Attempt> findFirstBySessionIdOrderByCreatedAtDesc(UUID sessionId);
}
