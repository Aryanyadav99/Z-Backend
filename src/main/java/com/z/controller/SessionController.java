package com.z.controller;

import com.z.dto.PageView;
import com.z.dto.SessionDto.*;
import com.z.security.AuthUser;
import com.z.service.*;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sessions")
public class SessionController {
    private final SessionService sessions;
    private final MentorService mentor;
    public SessionController(SessionService s, MentorService m) { this.sessions = s; this.mentor = m; }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public SessionSummary create(@AuthenticationPrincipal AuthUser u, @Valid @RequestBody CreateSessionRequest r) { return sessions.create(u.id(), r); }

    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser u, @PathVariable UUID id) { sessions.delete(u.id(), id); }

    @GetMapping
    public PageView<SessionSummary> list(@AuthenticationPrincipal AuthUser u, @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "20") int size) { return sessions.list(u.id(), page, size); }

    @GetMapping("/{id}") public SessionDetail get(@AuthenticationPrincipal AuthUser u, @PathVariable UUID id) { return sessions.detail(u.id(), id); }

    @PatchMapping("/{id}")
    public SessionSummary update(@AuthenticationPrincipal AuthUser u, @PathVariable UUID id, @Valid @RequestBody UpdateSessionRequest r) {
        return sessions.update(u.id(), id, r);
    }

    /** One AI mentoring turn (hint / question / debug / complexity), persisted with any mistakes found. */
    @PostMapping("/{id}/messages")
    public ChatResult message(@AuthenticationPrincipal AuthUser u, @PathVariable UUID id, @Valid @RequestBody MessageRequest r) {
        return mentor.reply(u.id(), id, r);
    }

    /** Submit code for DEBUG or OPTIMIZE analysis. */
    @PostMapping("/{id}/analyze")
    public ChatResult analyze(@AuthenticationPrincipal AuthUser u, @PathVariable UUID id, @Valid @RequestBody AnalyzeRequest r) {
        return mentor.analyze(u.id(), id, r);
    }

    @PostMapping("/{id}/attempts") @ResponseStatus(HttpStatus.CREATED)
    public AttemptView addAttempt(@AuthenticationPrincipal AuthUser u, @PathVariable UUID id, @Valid @RequestBody AttemptRequest r) {
        return sessions.addAttempt(u.id(), id, r);
    }

    @GetMapping("/{id}/attempts")
    public List<AttemptView> attempts(@AuthenticationPrincipal AuthUser u, @PathVariable UUID id) { return sessions.attempts(u.id(), id); }
}
