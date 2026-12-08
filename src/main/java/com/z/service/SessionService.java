package com.z.service;

import com.z.dto.PageView;
import com.z.dto.ProblemDto;
import com.z.dto.SessionDto.*;
import com.z.entity.*;
import com.z.exception.ApiException;
import com.z.exception.NotFoundException;
import com.z.mapper.Views;
import com.z.repository.*;
import java.util.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class SessionService {
    private final SessionRepository sessions;
    private final ProblemService problems;
    private final AttemptRepository attempts;
    private final AiMessageRepository messages;
    private final MistakeRepository mistakes;
    private final ProblemIngestionService ingestion;
    private final TransactionTemplate tx;

    public SessionService(SessionRepository s, ProblemService p, AttemptRepository a, AiMessageRepository m, MistakeRepository mk,
                          ProblemIngestionService ingestion, TransactionTemplate tx) {
        this.sessions = s; this.problems = p; this.attempts = a; this.messages = m; this.mistakes = mk;
        this.ingestion = ingestion; this.tx = tx;
    }

    public SessionSummary create(UUID userId, CreateSessionRequest r) {
        if ((r.problemId() == null) == (r.problem() == null))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Give either a problemId or a new problem");
        // Existing problems are owned and read before the external call, then checked again when saved.
        Problem existing = r.problemId() == null ? null : problems.owned(userId, r.problemId());
        String description = existing == null ? r.problem().description() : existing.getDescription();
        var metadata = ingestion.validate(userId, description);
        return tx.execute(st -> {
            Problem p;
            if (existing == null) {
                p = problems.createEntity(userId, new ProblemDto.ProblemRequest(metadata.title(),
                        description.strip(), r.problem().url(), metadata.difficulty(), metadata.pattern()));
            } else {
                p = problems.owned(userId, r.problemId());
                p.setTitle(metadata.title()); p.setPattern(metadata.pattern()); p.setDifficulty(metadata.difficulty());
            }
            ProblemSession s = new ProblemSession();
            s.setUserId(userId); s.setProblem(p); s.setLanguage(r.language());
            return Views.session(sessions.save(s));
        });
    }

    @Transactional(readOnly = true)
    public PageView<SessionSummary> list(UUID userId, int page, int size) {
        Instant since = Instant.now().minus(7, ChronoUnit.DAYS);
        return PageView.of(sessions.findByUserIdAndUpdatedAtAfterOrderByUpdatedAtDesc(userId, since, PageRequest.of(page, ProblemService.clamp(size))).map(Views::session));
    }

    @Transactional(readOnly = true)
    public SessionDetail detail(UUID userId, UUID id) {
        ProblemSession s = owned(userId, id);
        return new SessionDetail(Views.session(s),
                messages.findBySessionIdOrderByCreatedAtAsc(id).stream().map(Views::message).toList(),
                attempts.findBySessionIdOrderByCreatedAtAsc(id).stream().map(Views::attempt).toList(),
                mistakes.findBySessionIdOrderByCreatedAtAsc(id).stream().map(Views::mistake).toList());
    }

    @Transactional
    public SessionSummary update(UUID userId, UUID id, UpdateSessionRequest r) {
        ProblemSession s = owned(userId, id);
        if (r.status() != null) s.setStatus(r.status());
        if (r.language() != null) s.setLanguage(r.language());
        return Views.session(s);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        sessions.delete(owned(userId, id));
    }

    @Transactional
    public AttemptView addAttempt(UUID userId, UUID id, AttemptRequest r) {
        ProblemSession s = owned(userId, id);
        return Views.attempt(saveAttempt(s, r.code()));
    }

    @Transactional(readOnly = true)
    public List<AttemptView> attempts(UUID userId, UUID id) {
        owned(userId, id);
        return attempts.findBySessionIdOrderByCreatedAtAsc(id).stream().map(Views::attempt).toList();
    }

    /** Stores a new attempt only if the code changed since the last one. */
    Attempt saveAttempt(ProblemSession s, String code) {
        Optional<Attempt> last = attempts.findFirstBySessionIdOrderByCreatedAtDesc(s.getId());
        if (last.isPresent() && last.get().getCode().strip().equals(code.strip()) && last.get().getLanguage().equals(s.getLanguage()))
            return last.get();
        Attempt a = new Attempt();
        a.setSessionId(s.getId());
        a.setLanguage(s.getLanguage());
        a.setCode(code);
        return attempts.save(a);
    }

    public ProblemSession owned(UUID userId, UUID id) { return sessions.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Session")); }
}
