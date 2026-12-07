package com.z.security;

import com.z.exception.ApiException;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Verifies a Google Sign-In ID token with Google's tokeninfo endpoint (checks signature, expiry, audience). */
@Component
public class GoogleTokenVerifier {
  public record GoogleUser(String email, String name) {}

  private final RestClient http = RestClient.create("https://oauth2.googleapis.com");
  private final String clientId;

  public GoogleTokenVerifier(@Value("${z.google-client-id:}") String clientId) { this.clientId = clientId.trim(); }

  @SuppressWarnings("unchecked")
  public GoogleUser verify(String idToken) {
    if (clientId.isEmpty()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Google sign-in is not configured");
    Map<String, Object> info;
    try {
      info = http.get().uri(u -> u.path("/tokeninfo").queryParam("id_token", idToken).build()).retrieve().body(Map.class);
    } catch (RestClientException e) {
      throw new ApiException(HttpStatus.UNAUTHORIZED, "Google sign-in failed, please try again");
    }
    return check(info, clientId);
  }

  static GoogleUser check(Map<String, Object> info, String clientId) {
    if (info == null) throw bad();
    String iss = String.valueOf(info.get("iss"));
    if (!clientId.equals(info.get("aud"))) throw bad();
    if (!iss.equals("accounts.google.com") && !iss.equals("https://accounts.google.com")) throw bad();
    if (!"true".equals(String.valueOf(info.get("email_verified")))) throw bad();
    Object email = info.get("email");
    if (!(email instanceof String e) || e.isBlank()) throw bad();
    Object name = info.get("name");
    return new GoogleUser(e, name instanceof String n && !n.isBlank() ? n : e.substring(0, e.indexOf('@')));
  }

  private static ApiException bad() { return new ApiException(HttpStatus.UNAUTHORIZED, "Google account could not be verified"); }
}