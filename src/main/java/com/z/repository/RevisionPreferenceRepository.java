package com.z.repository;

import com.z.entity.RevisionPreference;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RevisionPreferenceRepository extends JpaRepository<RevisionPreference, UUID> {
    Optional<RevisionPreference> findByUserId(UUID userId);
}
