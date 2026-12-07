package com.z.service;

import com.z.dto.AuthDto.*;
import com.z.entity.User;
import com.z.enums.Role;
import com.z.exception.*;
import com.z.mapper.Views;
import com.z.repository.UserRepository;
import com.z.security.GoogleTokenVerifier;
import com.z.security.JwtService;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
  private final UserRepository users;
  private final JwtService jwt;
  private final AiUsageService usage;
  private final Set<String> adminEmails;
  private final GoogleTokenVerifier google;

  public AuthService(UserRepository users, JwtService jwt, AiUsageService usage, GoogleTokenVerifier google,
                     @Value("${z.admin-emails:}") String adminEmails) {
    this.users = users; this.jwt = jwt; this.usage = usage; this.google = google;
    this.adminEmails = new HashSet<>();
    for (String e : adminEmails.split(",")) if (!e.isBlank()) this.adminEmails.add(e.trim().toLowerCase(Locale.ROOT));
  }

  /** Only sign-in path: Google-verified email, so throwaway/fake emails cannot create accounts. */
  @Transactional
  public AuthResponse google(GoogleRequest r) {
    GoogleTokenVerifier.GoogleUser g = google.verify(r.credential());
    String email = g.email().trim().toLowerCase(Locale.ROOT);
    User u = users.findByEmailIgnoreCase(email).orElseGet(() -> {
      User n = new User();
      n.setEmail(email);
      n.setDisplayName(g.name().length() > 80 ? g.name().substring(0, 80) : g.name());
      n.setRole(adminEmails.contains(email) ? Role.ADMIN : Role.USER);
      return users.save(n);
    });
    return new AuthResponse(jwt.issue(u.getId(), u.getRole()), Views.user(u));
  }

  @Transactional(readOnly = true)
  public MeResponse me(UUID userId) {
    User u = users.findById(userId).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in"));
    return new MeResponse(Views.user(u), usage.usedToday(userId), usage.dailyQuota());
  }

  @Transactional
  public MeResponse updateProfile(UUID userId, UpdateProfileRequest r) {
    User u = users.findById(userId).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in"));
    u.setDisplayName(r.displayName().trim());
    return me(userId);
  }
}