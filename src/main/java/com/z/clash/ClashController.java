
package com.z.clash;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/**
 * ZClash API: public (no login), stateless.
 * Battle state lives in the shareable URL on the frontend.
 */
@RestController
@RequestMapping("/api/clash")
public class ClashController {
  private static final Pattern USER = Pattern.compile("^[A-Za-z0-9_.-]{1,40}$");

  private static final Set<String> LEVELS = Set.of("EASY", "MEDIUM", "HARD");

  private static final String LIST =
          "query list($limit:Int,$skip:Int,$filters:QuestionListFilterInput){" +
                  " questionList(categorySlug:\"\",limit:$limit,skip:$skip,filters:$filters){" +
                  " total:totalNum data{ titleSlug isPaidOnly } } }";

  private final LeetCodeClient lc;

  public ClashController(LeetCodeClient lc) {
    this.lc = lc;
  }

  public record CreateRequest(String p1, String p2, String d1, String d2) {}

  @PostMapping("/battles")
  public Map<String, Object> create(@RequestBody CreateRequest r) {

    String p1 = r.p1() == null ? "" : r.p1().trim();
    String p2 = r.p2() == null ? "" : r.p2().trim();

    if (!USER.matcher(p1).matches() ||
            !USER.matcher(p2).matches()) {
      return fail("Enter valid LeetCode usernames.");
    }

    if (!LEVELS.contains(r.d1()) || !LEVELS.contains(r.d2())) {
      return fail("Pick a difficulty for both rounds.");
    }

    if (p1.equalsIgnoreCase(p2)) {
      return fail("Both players need different LeetCode accounts.");
    }

    JsonNode u = lc.query(
            "query u($a:String!,$b:String!){ " +
                    "a:matchedUser(username:$a){username} " +
                    "b:matchedUser(username:$b){username} }",
            Map.of("a", p1, "b", p2)
    );

    if (u.path("a").isNull() || u.path("a").isMissingNode()) {
      return fail("LeetCode user \"" + p1 + "\" doesn't exist.");
    }

    if (u.path("b").isNull() || u.path("b").isMissingNode()) {
      return fail("LeetCode user \"" + p2 + "\" doesn't exist.");
    }

    String q1 = pick(r.d1(), null);
    String q2 = q1 == null ? null : pick(r.d2(), q1);

    if (q1 == null || q2 == null) {
      return fail("Couldn't find two free questions. Try again.");
    }

    Map<String, Object> out = new LinkedHashMap<>();

    out.put("ok", true);
    out.put("p1", u.path("a").path("username").asText());
    out.put("p2", u.path("b").path("username").asText());

    out.put("q1", q1);
    out.put("q2", q2);

    out.put("d1", r.d1());
    out.put("d2", r.d2());

    // Head start so the opponent can open the link
    out.put("start", System.currentTimeMillis() + 60_000);

    return out;
  }

  @GetMapping("/questions")
  public List<Map<String, Object>> questions(
          @RequestParam List<String> slugs) {

    List<Map<String, Object>> out = new ArrayList<>();

    for (String slug : slugs.subList(0, Math.min(2, slugs.size()))) {

      JsonNode q = lc.query(
              "query q($slug:String!){ " +
                      "question(titleSlug:$slug){ " +
                      "questionFrontendId title titleSlug difficulty stats topicTags{name} } }",
              Map.of("slug", slug)
      ).path("question");

      Map<String, Object> m = new LinkedHashMap<>();

      if (q.isNull() || q.isMissingNode()) {

        m.put("id", "?");
        m.put("title", slug);
        m.put("titleSlug", slug);
        m.put("difficulty", "Unknown");
        m.put("acRate", 0);
        m.put("tags", List.of());

      } else {

        double ac = 0;

        try {
          ac = Double.parseDouble(
                  new com.fasterxml.jackson.databind.ObjectMapper()
                          .readTree(q.path("stats").asText())
                          .path("acRate")
                          .asText()
                          .replace("%", "")
          );
        } catch (Exception ignored) {}

        List<String> tags = new ArrayList<>();

        q.path("topicTags").forEach(
                t -> tags.add(t.path("name").asText())
        );

        m.put("id", q.path("questionFrontendId").asText());
        m.put("title", q.path("title").asText());
        m.put("titleSlug", q.path("titleSlug").asText());
        m.put("difficulty", q.path("difficulty").asText());

        m.put("acRate", ac);
        m.put("tags", tags);
      }

      out.add(m);
    }

    return out;
  }

  @GetMapping("/submissions")
  public Map<String, Object> submissions(
          @RequestParam String p1,
          @RequestParam String p2) {

    JsonNode s = lc.query(
            "query s($a:String!,$b:String!){ " +
                    "a:recentAcSubmissionList(username:$a,limit:20){titleSlug timestamp} " +
                    "b:recentAcSubmissionList(username:$b,limit:20){titleSlug timestamp} }",
            Map.of("a", p1, "b", p2)
    );

    return Map.of(
            "p1", subs(s.path("a")),
            "p2", subs(s.path("b")),
            "fetchedAt", System.currentTimeMillis()
    );
  }

  private static List<Map<String, Object>> subs(JsonNode list) {

    List<Map<String, Object>> out = new ArrayList<>();

    list.forEach(x -> out.add(
            Map.of(
                    "titleSlug", x.path("titleSlug").asText(),
                    "timestampMs", x.path("timestamp").asLong() * 1000
            )
    ));

    return out;
  }

  private String pick(String difficulty, String exclude) {

    Map<String, Object> filters = Map.of("difficulty", difficulty);

    int total = lc.query(
            LIST,
            Map.of(
                    "limit", 1,
                    "skip", 0,
                    "filters", filters
            )
    ).path("questionList").path("total").asInt();

    for (int i = 0; i < 6; i++) {

      int skip = ThreadLocalRandom.current()
              .nextInt(Math.max(1, total - 20));

      List<String> free = new ArrayList<>();

      lc.query(
              LIST,
              Map.of(
                      "limit", 20,
                      "skip", skip,
                      "filters", filters
              )
      ).path("questionList").path("data").forEach(q -> {

        String slug = q.path("titleSlug").asText();

        if (!q.path("isPaidOnly").asBoolean() &&
                !slug.equals(exclude)) {
          free.add(slug);
        }
      });

      if (!free.isEmpty()) {
        return free.get(
                ThreadLocalRandom.current().nextInt(free.size())
        );
      }
    }

    return null;
  }

  private static Map<String, Object> fail(String error) {
    return Map.of("ok", false, "error", error);
  }
}
