package com.z.dto;

import com.z.enums.Difficulty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class ProblemDto {
  private ProblemDto() {}
  public record ProblemRequest(@Size(max = 300) String title,
                               @NotBlank @Size(max = 20000) String description,
                               @Size(max = 500) @Pattern(regexp = "^$|https?://.+", message = "must be a http(s) link") String url,
                               Difficulty difficulty,
                               @Size(max = 60) String pattern) {}
  public record ProblemView(UUID id, String title, String description, String url, Difficulty difficulty,
                            String pattern, Instant createdAt, Instant updatedAt) {}
}
