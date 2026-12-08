package com.z.repository;

import com.z.entity.RevisionItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RevisionItemRepository extends JpaRepository<RevisionItem, UUID> {
  /** Row lock so two concurrent submissions can't both bump the success count. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select i from RevisionItem i join fetch i.problem where i.id = :id and i.userId = :userId")
  Optional<RevisionItem> lockByIdAndUserId(@Param("id") UUID id, @Param("userId") UUID userId);

  boolean existsByUserIdAndProblemId(UUID userId, UUID problemId);

  @Query("select i from RevisionItem i join fetch i.problem where i.userId = :userId and i.id in :ids")
  List<RevisionItem> findAllForUser(@Param("userId") UUID userId, @Param("ids") Collection<UUID> ids);
}
