package com.z.dto;

import com.z.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class AuthDto {
  private AuthDto() {}
  public record RegisterRequest(@NotBlank @Email @Size(max = 254) String email,
                                @NotBlank @Size(min = 8, max = 100) String password,
                                @NotBlank @Size(max = 80) String displayName) {}
  public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}
  public record UserView(UUID id, String email, String displayName, Role role, Instant createdAt) {}
  public record AuthResponse(String token, UserView user) {}
  public record MeResponse(UserView user, long aiUsedToday, int aiDailyQuota) {}
  public record UpdateProfileRequest(@NotBlank @Size(max = 80) String displayName) {}
}
