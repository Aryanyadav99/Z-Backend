package com.z.repository;

import com.z.entity.MistakeRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MistakeRepository extends JpaRepository<MistakeRecord, UUID> {
  List<MistakeRecord> findBySessionIdOrderByCreatedAtAsc(UUID sessionId);
}
