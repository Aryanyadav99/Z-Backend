package com.z.controller;

import com.z.dto.PageView;
import com.z.dto.RevisionDto.*;
import com.z.security.AuthUser;
import com.z.service.RevisionService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/revision")
public class RevisionController {
  private final RevisionService revision;
  public RevisionController(RevisionService revision) { this.revision = revision; }

  @GetMapping("/today") public TodayView today(@AuthenticationPrincipal AuthUser u) { return revision.today(u.id()); }
  @GetMapping("/preferences") public PreferenceView pref(@AuthenticationPrincipal AuthUser u) { return revision.preference(u.id()); }
  @PutMapping("/preferences") public PreferenceView setPref(@AuthenticationPrincipal AuthUser u, @Valid @RequestBody PreferenceRequest r) {
    return revision.setPreference(u.id(), r);
  }
  @PostMapping("/items/{id}/attempts")
  public SubmitResult submit(@AuthenticationPrincipal AuthUser u, @PathVariable UUID id, @Valid @RequestBody SubmitRequest r) {
    return revision.submit(u.id(), id, r);
  }
  @GetMapping("/history")
  public PageView<HistoryEntry> history(@AuthenticationPrincipal AuthUser u, @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) { return revision.history(u.id(), page, size); }
  @GetMapping("/progress") public ProgressView progress(@AuthenticationPrincipal AuthUser u) { return revision.progress(u.id()); }
}
