package com.z.service;

import com.z.dto.PageView;
import com.z.dto.ReportDto.*;
import com.z.enums.MistakeCategory;
import com.z.exception.NotFoundException;
import com.z.repository.MistakeRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;

/** Reports are pure database aggregation over the user's stored sessions, attempts and mistakes. No AI calls. */
@Service
public class ReportService {
  private static final String PATTERN = "COALESCE(NULLIF(p.pattern, ''), 'Unspecified')";
  private final NamedParameterJdbcTemplate jdbc;
  private final Clock clock;
  private final MistakeRepository mistakes;
  public ReportService(NamedParameterJdbcTemplate jdbc, Clock clock, MistakeRepository mistakes) { this.jdbc = jdbc; this.clock = clock; this.mistakes = mistakes; }

  private static final class Acc {
    long problems, sessions, attempts, mistakes; double confSum;
    final EnumMap<MistakeCategory, Long> cats = new EnumMap<>(MistakeCategory.class);
    final EnumMap<MistakeCategory, Long> catProblems = new EnumMap<>(MistakeCategory.class);
    final List<Long> perSession = new ArrayList<>();
  }

  private Map<String, Acc> aggregate(UUID userId) {
    var params = new MapSqlParameterSource("u", userId);
    Map<String, Acc> m = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    jdbc.query("SELECT " + PATTERN + ", COUNT(DISTINCT p.id), COUNT(DISTINCT s.id) FROM problem_sessions s JOIN problems p ON p.id = s.problem_id WHERE s.user_id = :u GROUP BY 1",
        params, rs -> { Acc a = m.computeIfAbsent(rs.getString(1), k -> new Acc()); a.problems += rs.getLong(2); a.sessions += rs.getLong(3); });
    jdbc.query("SELECT " + PATTERN + ", COUNT(a.id) FROM attempts a JOIN problem_sessions s ON s.id = a.session_id JOIN problems p ON p.id = s.problem_id WHERE s.user_id = :u GROUP BY 1",
        params, rs -> { m.computeIfAbsent(rs.getString(1), k -> new Acc()).attempts += rs.getLong(2); });
    jdbc.query("""
        SELECT %s, mk.category, COUNT(*), COUNT(DISTINCT p.id), SUM(mk.confidence)
        FROM mistake_records mk JOIN problem_sessions s ON s.id = mk.session_id JOIN problems p ON p.id = s.problem_id
        WHERE mk.user_id = :u GROUP BY 1, 2""".formatted(PATTERN), params, rs -> {
      Acc a = m.computeIfAbsent(rs.getString(1), k -> new Acc());
      MistakeCategory c = MistakeCategory.valueOf(rs.getString(2));
      a.cats.put(c, rs.getLong(3));
      a.catProblems.put(c, rs.getLong(4));
      a.mistakes += rs.getLong(3);
      a.confSum += rs.getDouble(5);
    });
    jdbc.query("""
        SELECT %s, s.id, COUNT(mk.id) FROM problem_sessions s JOIN problems p ON p.id = s.problem_id
        LEFT JOIN mistake_records mk ON mk.session_id = s.id
        WHERE s.user_id = :u GROUP BY 1, 2, s.created_at ORDER BY s.created_at""".formatted(PATTERN), params,
        rs -> { m.computeIfAbsent(rs.getString(1), k -> new Acc()).perSession.add(rs.getLong(3)); });
    return m;
  }

  private static PatternSummary summary(String pattern, Acc a) {
    double avg = a.mistakes == 0 ? 0 : a.confSum / a.mistakes;
    List<CategoryCount> cats = a.cats.entrySet().stream().map(e -> new CategoryCount(e.getKey(), e.getValue())).toList();
    return new PatternSummary(pattern, a.problems, a.sessions, a.attempts, a.mistakes, cats, Math.round(avg * 100) / 100.0,
        InsightRules.assess(a.problems, a.mistakes, avg), InsightRules.improving(a.perSession));
  }

  @Transactional(readOnly = true)
  public List<PatternSummary> patterns(UUID userId) {
    return aggregate(userId).entrySet().stream().map(e -> summary(e.getKey(), e.getValue())).toList();
  }

  @Transactional(readOnly = true)
  public PatternDetail pattern(UUID userId, String pattern) {
    Acc a = aggregate(userId).get(pattern);
    if (a == null) throw new NotFoundException("Pattern");
    return new PatternDetail(summary(pattern, a), mistakes(userId, null, pattern, 0, 20).items());
  }

  @Transactional(readOnly = true)
  public Overview overview(UUID userId) {
    Map<String, Acc> m = aggregate(userId);
    long problems = 0, sessions = 0, attempts = 0, mistakes = 0;
    EnumMap<MistakeCategory, Long> cats = new EnumMap<>(MistakeCategory.class);
    List<String> problematic = new ArrayList<>(), improving = new ArrayList<>();
    List<RepeatedMistake> logic = new ArrayList<>(), impl = new ArrayList<>();
    List<PatternSummary> sums = new ArrayList<>();
    for (var e : m.entrySet()) {
      Acc a = e.getValue();
      problems += a.problems; sessions += a.sessions; attempts += a.attempts; mistakes += a.mistakes;
      a.cats.forEach((c, n) -> cats.merge(c, n, Long::sum));
      PatternSummary s = summary(e.getKey(), a);
      sums.add(s);
      if (s.improving()) improving.add(e.getKey());
      // "Repeated" = the same category showed up across at least two different problems in this pattern.
      long lp = a.catProblems.getOrDefault(MistakeCategory.LOGIC_ERROR, 0L);
      if (lp >= 2) logic.add(new RepeatedMistake(e.getKey(), MistakeCategory.LOGIC_ERROR, a.cats.get(MistakeCategory.LOGIC_ERROR), lp));
      long ip = a.catProblems.getOrDefault(MistakeCategory.IMPLEMENTATION_ERROR, 0L);
      if (ip >= 2) impl.add(new RepeatedMistake(e.getKey(), MistakeCategory.IMPLEMENTATION_ERROR, a.cats.get(MistakeCategory.IMPLEMENTATION_ERROR), ip));
    }
    sums.stream().filter(s -> s.assessment() == Assessment.WEAKNESS)
        .sorted(Comparator.comparingLong(PatternSummary::mistakes).reversed()).forEach(s -> problematic.add(s.pattern()));
    MistakeCategory top = cats.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    return new Overview(problems, sessions, attempts, mistakes,
        cats.entrySet().stream().map(e -> new CategoryCount(e.getKey(), e.getValue())).toList(), top, problematic, improving,
        logic, impl, cats.getOrDefault(MistakeCategory.PATTERN_IDENTIFICATION_ERROR, 0L),
        cats.getOrDefault(MistakeCategory.COMPLEXITY_ERROR, 0L), trend(userId));
  }

  private List<WeekPoint> trend(UUID userId) {
    LocalDate thisWeek = LocalDate.now(clock).with(DayOfWeek.MONDAY);
    LocalDate since = thisWeek.minusWeeks(7);
    var params = new MapSqlParameterSource("u", userId).addValue("since", Timestamp.from(since.atStartOfDay(ZoneOffset.UTC).toInstant()));
    Map<LocalDate, long[]> w = new HashMap<>();
    jdbc.query("SELECT date_trunc('week', created_at AT TIME ZONE 'UTC')::date, COUNT(*) FROM problem_sessions WHERE user_id = :u AND created_at >= :since GROUP BY 1",
        params, rs -> { w.computeIfAbsent(rs.getObject(1, LocalDate.class), k -> new long[2])[0] = rs.getLong(2); });
    jdbc.query("SELECT date_trunc('week', created_at AT TIME ZONE 'UTC')::date, COUNT(*) FROM mistake_records WHERE user_id = :u AND created_at >= :since GROUP BY 1",
        params, rs -> { w.computeIfAbsent(rs.getObject(1, LocalDate.class), k -> new long[2])[1] = rs.getLong(2); });
    List<WeekPoint> out = new ArrayList<>();
    for (int i = 0; i < 8; i++) {
      LocalDate d = since.plusWeeks(i);
      long[] v = w.getOrDefault(d, new long[2]);
      out.add(new WeekPoint(d, v[0], v[1]));
    }
    return out;
  }

  @Transactional
  public void deleteMistake(UUID userId, UUID mistakeId) {
    var mistake = mistakes.findById(mistakeId).orElseThrow(() -> new NotFoundException("Mistake"));
    if (!mistake.getUserId().equals(userId)) throw new NotFoundException("Mistake");
    mistakes.delete(mistake);
  }

  @Transactional
  public void resetPatternMistakes(UUID userId, String pattern, MistakeCategory category) {
    var params = new MapSqlParameterSource("u", userId).addValue("pat", pattern);
    StringBuilder sql = new StringBuilder("DELETE FROM mistake_records mk USING problem_sessions s, problems p "
        + "WHERE mk.session_id = s.id AND s.problem_id = p.id AND mk.user_id = :u AND lower(" + PATTERN + ") = lower(:pat)");
    if (category != null) { sql.append(" AND mk.category = :c"); params.addValue("c", category.name()); }
    jdbc.update(sql.toString(), params);
  }

  @Transactional(readOnly = true)
  public PageView<MistakeEntry> mistakes(UUID userId, MistakeCategory category, String pattern, int page, int size) {
    int s = ProblemService.clamp(size);
    var params = new MapSqlParameterSource("u", userId).addValue("lim", s).addValue("off", page * s);
    StringBuilder where = new StringBuilder(" WHERE mk.user_id = :u");
    if (category != null) { where.append(" AND mk.category = :c"); params.addValue("c", category.name()); }
    if (pattern != null && !pattern.isBlank()) { where.append(" AND lower(" + PATTERN + ") = lower(:pat)"); params.addValue("pat", pattern); }
    String from = " FROM mistake_records mk JOIN problem_sessions s ON s.id = mk.session_id JOIN problems p ON p.id = s.problem_id";
    List<MistakeEntry> rows = jdbc.query("SELECT mk.id, mk.category, mk.description, mk.confidence, p.title, " + PATTERN + ", s.id, mk.created_at"
        + from + where + " ORDER BY mk.created_at DESC LIMIT :lim OFFSET :off", params,
        (rs, i) -> new MistakeEntry(rs.getObject(1, UUID.class), MistakeCategory.valueOf(rs.getString(2)), rs.getString(3),
            rs.getDouble(4), rs.getString(5), rs.getString(6), rs.getObject(7, UUID.class), rs.getTimestamp(8).toInstant()));
    Long total = jdbc.queryForObject("SELECT COUNT(*)" + from + where, params, Long.class);
    return new PageView<>(rows, page, s, total == null ? 0 : total);
  }
}
