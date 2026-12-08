package com.z.repository;

import com.z.entity.RevisionAttempt;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RevisionAttemptRepository extends JpaRepository<RevisionAttempt, UUID> {}
