package com.z.entity;

import com.z.enums.Role;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity @Table(name = "users") @Getter @Setter @NoArgsConstructor
public class User extends BaseEntity {
  private String email;
  private String passwordHash;
  private String displayName;
  @Enumerated(EnumType.STRING) private Role role = Role.USER;
}
