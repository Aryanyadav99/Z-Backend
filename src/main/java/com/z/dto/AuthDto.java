package com.z.dto;

import com.z.enums.Role;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.UUID;

public final class AuthDto {
  private AuthDto() {}
  public record GoogleRequest(@NotBlank @Size(max = 4096) String credential) {}
  public record UserView(UUID id, String email, String displayName, Role role, Instant createdAt) {}
  public record AuthResponse(String token, UserView user) {}
  public record MeResponse(UserView user, long aiUsedToday, int aiDailyQuota) {}
  public record UpdateProfileRequest(@NotBlank @Size(max = 80) String displayName) {}
}