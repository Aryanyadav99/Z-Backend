package com.z.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ChatRequest(
    @NotBlank @Size(max = 300) String title,
    @NotBlank @Size(max = 20000) String description,
    @Size(max = 60) String pattern,
    @NotBlank @Pattern(regexp = "java|cpp|python") String language,
    @Size(max = 30000) String code,
    @NotBlank @Pattern(regexp = "STUCK|DEBUG|OPTIMIZE|CHAT") String mode,
    @NotBlank @Size(max = 4000) String message,
    @Valid @Size(max = 12) List<Turn> history) {
  public record Turn(@NotBlank @Pattern(regexp = "user|assistant") String role, @NotBlank @Size(max = 6000) String content) {}
}
