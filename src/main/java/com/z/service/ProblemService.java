package com.z.service;

import com.z.dto.PageView;
import com.z.dto.ProblemDto.ProblemRequest;
import com.z.dto.ProblemDto.ProblemView;
import com.z.entity.Problem;
import com.z.exception.NotFoundException;
import com.z.mapper.Views;
import com.z.repository.ProblemRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ProblemService {
  private final ProblemRepository problems;
  public ProblemService(ProblemRepository problems) { this.problems = problems; }

  @Transactional
  public Problem createEntity(UUID userId, ProblemRequest r) {
    Problem p = new Problem();
    p.setUserId(userId);
    apply(p, r);
    return problems.save(p);
  }

  @Transactional public ProblemView create(UUID userId, ProblemRequest r) { return Views.problem(createEntity(userId, r)); }

  @Transactional(readOnly = true)
  public PageView<ProblemView> list(UUID userId, int page, int size) {
    return PageView.of(problems.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(page, clamp(size))).map(Views::problem));
  }

  @Transactional(readOnly = true) public ProblemView get(UUID userId, UUID id) { return Views.problem(owned(userId, id)); }

  @Transactional
  public ProblemView update(UUID userId, UUID id, ProblemRequest r) {
    Problem p = owned(userId, id);
    apply(p, r);
    return Views.problem(p);
  }

  @Transactional public void delete(UUID userId, UUID id) { problems.delete(owned(userId, id)); }

  public Problem owned(UUID userId, UUID id) { return problems.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Problem")); }

  private static void apply(Problem p, ProblemRequest r) {
    p.setTitle(r.title() == null || r.title().isBlank() ? "DSA Problem" : r.title().trim());
    p.setDescription(r.description());
    p.setUrl(r.url() == null || r.url().isBlank() ? null : r.url().trim());
    p.setDifficulty(r.difficulty());
    p.setPattern(r.pattern() == null || r.pattern().isBlank() ? null : r.pattern().trim());
  }

  static int clamp(int size) { return Math.max(1, Math.min(size, 100)); }
}
