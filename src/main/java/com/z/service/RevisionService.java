package com.z.service;

import com.z.dto.PageView;
import com.z.dto.RevisionDto.*;
import com.z.entity.Problem;
import com.z.entity.RevisionAttempt;
import com.z.entity.RevisionItem;
import com.z.entity.RevisionPreference;
import com.z.enums.RevisionStatus;
import com.z.exception.ApiException;
import com.z.exception.NotFoundException;
import com.z.repository.RevisionAttemptRepository;
import com.z.repository.RevisionItemRepository;
import com.z.repository.RevisionPreferenceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.*;
import java.util.*;

@Service
public class RevisionService {
  private final RevisionItemRepository items;
  private final RevisionAttemptRepository attempts;
  private final RevisionPreferenceRepository prefs;
  private final NamedParameterJdbcTemplate jdbc;
  private final Clock clock;
  private final Duration minGap;

  public RevisionService(RevisionItemRepository items, RevisionAttemptRepository attempts, RevisionPreferenceRepository prefs,
                         NamedParameterJdbcTemplate jdbc, Clock clock, @Value("${z.revision.min-gap-hours:12}") long minGapHours) {
    this.items = items; this.attempts = attempts; this.prefs = prefs; this.jdbc = jdbc; this.clock = clock;
    this.minGap = Duration.ofHours(minGapHours);
  }

  /** Idempotent: one revision item per (user, problem). */
  public void ensureItem(UUID userId, UUID problemId) {
    jdbc.update("INSERT INTO revision_items (user_id, problem_id) VALUES (:u, :p) ON CONFLICT (user_id, problem_id) DO NOTHING",
        new MapSqlParameterSource("u", userId).addValue("p", problemId));
  }

  @Transactional(readOnly = true)
  public PreferenceView preference(UUID userId) { return new PreferenceView(dailyCount(userId)); }

  @Transactional
  public PreferenceView setPreference(UUID userId, PreferenceRequest r) {
    RevisionPreference p = prefs.findByUserId(userId).orElseGet(() -> { var n = new RevisionPreference(); n.setUserId(userId); return n; });
    p.setDailyCount(r.dailyCount());
    prefs.save(p);
    return new PreferenceView(p.getDailyCount());
  }

  private int dailyCount(UUID userId) { return prefs.findByUserId(userId).map(RevisionPreference::getDailyCount).orElse(3); }

  @Transactional(readOnly = true)
  public TodayView today(UUID userId) {
    LocalDate date = LocalDate.now(clock);
    Instant dayStart = date.atStartOfDay(ZoneOffset.UTC).toInstant();
    Instant yesterday = dayStart.minus(Duration.ofDays(1));
    int n = dailyCount(userId);
    var params = new MapSqlParameterSource("u", userId);
    Map<UUID, Instant> lastAttempt = new HashMap<>();
    List<RevisionSelector.Candidate> cands = jdbc.query("""
        SELECT i.id,
          COALESCE(mk.logic,0) logic, COALESCE(mk.impl,0) impl, COALESCE(mk.pat,0) pat,
          COALESCE(h.hints,0) hints, COALESCE(ra.failed,0) failed, ra.last_at
        FROM revision_items i
        LEFT JOIN (SELECT s.problem_id,
            COUNT(*) FILTER (WHERE m.category='LOGIC_ERROR') logic,
            COUNT(*) FILTER (WHERE m.category='IMPLEMENTATION_ERROR') impl,
            COUNT(*) FILTER (WHERE m.category='PATTERN_IDENTIFICATION_ERROR') pat
          FROM mistake_records m JOIN problem_sessions s ON s.id = m.session_id
          WHERE m.user_id = :u GROUP BY s.problem_id) mk ON mk.problem_id = i.problem_id
        LEFT JOIN (SELECT s.problem_id, COUNT(*) hints
          FROM ai_messages a JOIN problem_sessions s ON s.id = a.session_id
          WHERE s.user_id = :u AND a.response_type IN ('HINT','QUESTION') GROUP BY s.problem_id) h ON h.problem_id = i.problem_id
        LEFT JOIN (SELECT item_id, COUNT(*) FILTER (WHERE NOT accepted) failed, MAX(created_at) last_at
          FROM revision_attempts WHERE user_id = :u GROUP BY item_id) ra ON ra.item_id = i.id
        WHERE i.user_id = :u AND i.status <> 'COMPLETED'
        """, params, (rs, i) -> {
      UUID id = rs.getObject("id", UUID.class);
      Timestamp last = rs.getTimestamp("last_at");
      if (last != null) lastAttempt.put(id, last.toInstant());
      boolean seenYesterday = last != null && !last.toInstant().isBefore(yesterday) && last.toInstant().isBefore(dayStart);
      return new RevisionSelector.Candidate(id, RevisionSelector.struggleScore(rs.getLong("logic"), rs.getLong("impl"),
          rs.getLong("pat"), rs.getLong("hints"), rs.getLong("failed")), seenYesterday);
    });
    List<UUID> picked = RevisionSelector.select(cands, n, Objects.hash(userId, date));
    Map<UUID, RevisionItem> byId = new HashMap<>();
    if (!picked.isEmpty()) items.findAllForUser(userId, picked).forEach(i -> byId.put(i.getId(), i));
    List<RevisionCard> cards = picked.stream().map(byId::get).filter(Objects::nonNull).map(i -> {
      Problem p = i.getProblem();
      Instant la = lastAttempt.get(i.getId());
      return new RevisionCard(i.getId(), p.getId(), p.getTitle(), p.getDifficulty(), p.getPattern(), p.getUrl(),
          i.getSuccessCount(), i.getStatus(), i.getLastSuccessAt(), la != null && !la.isBefore(dayStart));
    }).toList();
    return new TodayView(date, n, cards);
  }

  /** Enforces the two-success rule in one transaction with the item row locked. */
  @Transactional
  public SubmitResult submit(UUID userId, UUID itemId, SubmitRequest r) {
    RevisionItem item = items.lockByIdAndUserId(itemId, userId).orElseThrow(() -> new NotFoundException("Revision question"));
    if (item.getStatus() == RevisionStatus.COMPLETED)
      throw new ApiException(HttpStatus.CONFLICT, "This question is already completed");
    Instant now = clock.instant();
    boolean counted = RevisionRules.countsAsSuccess(r.accepted(), item.getLastSuccessAt(), now, minGap);

    RevisionAttempt a = new RevisionAttempt();
    a.setItemId(item.getId());
    a.setUserId(userId);
    a.setLanguage(r.language());
    a.setCode(r.code());
    a.setAccepted(r.accepted());
    a.setCounted(counted);
    attempts.save(a);
    if (counted) item.recordSuccess(now);

    String msg;
    if (!r.accepted()) msg = "Not accepted, so it doesn't count. The question stays in your revision list.";
    else if (!counted) msg = "Accepted, but your last success was less than " + minGap.toHours()
        + "h ago, so it doesn't count as a separate revision. Try again later.";
    else if (item.getStatus() == RevisionStatus.COMPLETED) msg = "Second successful revision — question completed and removed from your list.";
    else msg = "First successful revision! Solve it once more later to complete it.";
    return new SubmitResult(a.getId(), r.accepted(), counted, item.getSuccessCount(), item.getStatus(), msg);
  }

  @Transactional(readOnly = true)
  public PageView<HistoryEntry> history(UUID userId, int page, int size) {
    int s = ProblemService.clamp(size);
    var params = new MapSqlParameterSource("u", userId).addValue("lim", s).addValue("off", page * s);
    List<HistoryEntry> rows = jdbc.query("""
        SELECT a.id, a.item_id, p.title, p.pattern, a.language, a.accepted, a.counted, a.created_at
        FROM revision_attempts a JOIN revision_items i ON i.id = a.item_id JOIN problems p ON p.id = i.problem_id
        WHERE a.user_id = :u ORDER BY a.created_at DESC LIMIT :lim OFFSET :off
        """, params, (rs, i) -> new HistoryEntry(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getString(3),
        rs.getString(4), rs.getString(5), rs.getBoolean(6), rs.getBoolean(7), rs.getTimestamp(8).toInstant()));
    Long total = jdbc.queryForObject("SELECT COUNT(*) FROM revision_attempts WHERE user_id = :u", params, Long.class);
    return new PageView<>(rows, page, s, total == null ? 0 : total);
  }

  @Transactional(readOnly = true)
  public ProgressView progress(UUID userId) {
    var params = new MapSqlParameterSource("u", userId);
    Map<String, Long> byStatus = new HashMap<>();
    jdbc.query("SELECT status, COUNT(*) FROM revision_items WHERE user_id = :u GROUP BY status", params,
        rs -> { byStatus.put(rs.getString(1), rs.getLong(2)); });
    LocalDate today = LocalDate.now(clock);
    params.addValue("since", Timestamp.from(today.minusDays(13).atStartOfDay(ZoneOffset.UTC).toInstant()));
    Map<LocalDate, DayCount> days = new HashMap<>();
    jdbc.query("""
        SELECT (created_at AT TIME ZONE 'UTC')::date d, COUNT(*), COUNT(*) FILTER (WHERE counted)
        FROM revision_attempts WHERE user_id = :u AND created_at >= :since GROUP BY 1
        """, params, rs -> { LocalDate d = rs.getObject(1, LocalDate.class); days.put(d, new DayCount(d, rs.getLong(2), rs.getLong(3))); });
    List<DayCount> last14 = new ArrayList<>();
    for (int i = 13; i >= 0; i--) { LocalDate d = today.minusDays(i); last14.add(days.getOrDefault(d, new DayCount(d, 0, 0))); }
    DayCount t = last14.get(last14.size() - 1);
    return new ProgressView(dailyCount(userId), byStatus.getOrDefault("ACTIVE", 0L), byStatus.getOrDefault("DONE_ONCE", 0L),
        byStatus.getOrDefault("COMPLETED", 0L), t.attempts(), t.successes(), last14);
  }
}
