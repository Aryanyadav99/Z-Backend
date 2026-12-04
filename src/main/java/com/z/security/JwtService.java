package com.z.security;

import com.z.enums.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
  private final SecretKey key;
  private final Duration ttl;

  public JwtService(@Value("${z.jwt.secret}") String secret, @Value("${z.jwt.ttl-hours:72}") long ttlHours) {
    if (secret == null || secret.length() < 32)
      throw new IllegalStateException("Z_JWT_SECRET must be set to at least 32 characters");
    this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    this.ttl = Duration.ofHours(ttlHours);
  }

  public String issue(UUID userId, Role role) {
    Instant now = Instant.now();
    return Jwts.builder().subject(userId.toString()).claim("role", role.name())
        .issuedAt(Date.from(now)).expiration(Date.from(now.plus(ttl))).signWith(key).compact();
  }

  /** Returns empty for missing, expired, or tampered tokens. */
  public Optional<AuthUser> verify(String token) {
    try {
      Claims c = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
      return Optional.of(new AuthUser(UUID.fromString(c.getSubject()), Role.valueOf(c.get("role", String.class))));
    } catch (Exception e) {
      return Optional.empty();
    }
  }
}
