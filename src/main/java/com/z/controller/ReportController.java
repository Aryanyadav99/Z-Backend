package com.z.controller;

import com.z.dto.PageView;
import com.z.dto.ReportDto.*;
import com.z.enums.MistakeCategory;
import com.z.security.AuthUser;
import com.z.service.ReportService;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
  private final ReportService reports;
  public ReportController(ReportService reports) { this.reports = reports; }

  @GetMapping("/overview") public Overview overview(@AuthenticationPrincipal AuthUser u) { return reports.overview(u.id()); }
  @GetMapping("/patterns") public List<PatternSummary> patterns(@AuthenticationPrincipal AuthUser u) { return reports.patterns(u.id()); }
  @GetMapping("/patterns/{pattern}") public PatternDetail pattern(@AuthenticationPrincipal AuthUser u, @PathVariable String pattern) {
    return reports.pattern(u.id(), pattern);
  }
  @DeleteMapping("/mistakes/{id}") @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
  public void deleteMistake(@AuthenticationPrincipal AuthUser u, @PathVariable java.util.UUID id) { reports.deleteMistake(u.id(), id); }

  @DeleteMapping("/mistakes/reset/{pattern}/{category}") @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
  public void resetPatternMistakes(@AuthenticationPrincipal AuthUser u, @PathVariable String pattern,
                                   @PathVariable MistakeCategory category) { reports.resetPatternMistakes(u.id(), pattern, category); }

  @GetMapping("/mistakes")
  public PageView<MistakeEntry> mistakes(@AuthenticationPrincipal AuthUser u, @RequestParam(required = false) MistakeCategory category,
                                         @RequestParam(required = false) String pattern, @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "20") int size) {
    return reports.mistakes(u.id(), category, pattern, page, size);
  }
}
