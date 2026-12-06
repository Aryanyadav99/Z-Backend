package com.z.repository;

import com.z.entity.AiUsageRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.UUID;

public interface AiUsageRepository extends JpaRepository<AiUsageRecord, UUID> {
  long countByUserIdAndCreatedAtGreaterThanEqual(UUID userId, Instant since);
}
