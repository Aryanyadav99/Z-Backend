package com.z.controller;

import com.z.dto.PageView;
import com.z.dto.ProblemDto.*;
import com.z.security.AuthUser;
import com.z.service.ProblemService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/problems")
public class ProblemController {
  private final ProblemService problems;
  public ProblemController(ProblemService problems) { this.problems = problems; }

  @PostMapping @ResponseStatus(HttpStatus.CREATED)
  public ProblemView create(@AuthenticationPrincipal AuthUser u, @Valid @RequestBody ProblemRequest r) { return problems.create(u.id(), r); }

  @GetMapping
  public PageView<ProblemView> list(@AuthenticationPrincipal AuthUser u, @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "20") int size) { return problems.list(u.id(), page, size); }

  @GetMapping("/{id}") public ProblemView get(@AuthenticationPrincipal AuthUser u, @PathVariable UUID id) { return problems.get(u.id(), id); }

  @PutMapping("/{id}")
  public ProblemView update(@AuthenticationPrincipal AuthUser u, @PathVariable UUID id, @Valid @RequestBody ProblemRequest r) {
    return problems.update(u.id(), id, r);
  }

  @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@AuthenticationPrincipal AuthUser u, @PathVariable UUID id) { problems.delete(u.id(), id); }
}
