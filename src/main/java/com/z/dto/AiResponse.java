package com.z.dto;

import com.z.enums.MistakeCategory;
import com.z.enums.ResponseType;

import java.util.List;

/** Validated structured answer from the model. Optional fields may be null. */
public record AiResponse(ResponseType responseType, String message, String question, List<String> options,
                         String correctPattern, List<Mistake> mistakes, Complexity complexity,
                         Boolean isOptimal, String nextStep, String problemTitle, String problemPattern,
                         String problemDifficulty) {
  public record Mistake(MistakeCategory category, String description, String evidence, double confidence) {}
  public record Complexity(String time, String space) {}
}
