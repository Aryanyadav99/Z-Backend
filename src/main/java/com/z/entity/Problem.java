package com.z.entity;

import com.z.enums.Difficulty;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity @Table(name = "problems") @Getter @Setter @NoArgsConstructor
public class Problem extends BaseEntity {
  private UUID userId;
  private String title;
  private String description;
  private String url;
  @Enumerated(EnumType.STRING) private Difficulty difficulty;
  private String pattern;
}
