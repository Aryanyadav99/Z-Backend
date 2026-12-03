
package com.z.clash;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.z.exception.ApiException;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/**
 * Thin proxy to LeetCode's public GraphQL API.
 * Browsers cannot call it directly because of CORS.
 */
@Component
public class LeetCodeClient {

  private final ObjectMapper json;

  private final HttpClient http = HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(10))
          .build();

  public LeetCodeClient(ObjectMapper json) {
    this.json = json;
  }

  public JsonNode query(String query, Map<String, Object> variables) {

    try {

      // 1. Convert GraphQL query and variables into JSON
      String body = json.writeValueAsString(
              Map.of(
                      "query", query,
                      "variables", variables
              )
      );

      // 2. Build HTTP POST request
      HttpRequest req = HttpRequest.newBuilder(
                      URI.create("https://leetcode.com/graphql")
              )
              .timeout(Duration.ofSeconds(15))
              .header("Content-Type", "application/json")
              .header("Referer", "https://leetcode.com")
              .header("User-Agent", "Mozilla/5.0 (compatible; ZLeet/1.0)")
              .POST(HttpRequest.BodyPublishers.ofString(body))
              .build();

      // 3. Send request and receive response
      HttpResponse<String> res = http.send(
              req,
              HttpResponse.BodyHandlers.ofString()
      );

      // 4. Handle HTTP errors
      if (res.statusCode() >= 400) {
        throw new ApiException(
                HttpStatus.BAD_GATEWAY,
                "LeetCode is not responding right now (status "
                        + res.statusCode() + ")."
        );
      }

      // 5. Convert JSON response into JsonNode
      JsonNode root = json.readTree(res.body());

      // 6. Handle GraphQL errors
      if (root.has("errors") && root.get("errors").size() > 0) {
        throw new ApiException(
                HttpStatus.BAD_GATEWAY,
                root.get("errors")
                        .get(0)
                        .path("message")
                        .asText("LeetCode request failed.")
        );
      }

      // 7. Return only the data portion
      return root.path("data");

    } catch (ApiException e) {

      throw e;

    } catch (InterruptedException e) {

      Thread.currentThread().interrupt();

      throw new ApiException(
              HttpStatus.BAD_GATEWAY,
              "LeetCode request interrupted."
      );

    } catch (Exception e) {

      throw new ApiException(
              HttpStatus.BAD_GATEWAY,
              "LeetCode request failed."
      );
    }
  }
}
