package com.z.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity @Table(name = "revision_preferences") @Getter @Setter @NoArgsConstructor
public class RevisionPreference extends BaseEntity {
  private UUID userId;
  private int dailyCount = 3;
}
