package com.z.service;

import com.z.dto.AuthDto.*;
import com.z.entity.User;
import com.z.enums.Role;
import com.z.exception.ApiException;
import com.z.mapper.Views;
import com.z.repository.UserRepository;
import com.z.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthService {
  private final UserRepository users;
  private final PasswordEncoder encoder;
  private final JwtService jwt;
  private final AiUsageService usage;
  private final Set<String> adminEmails;

  public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt, AiUsageService usage,
                     @Value("${z.admin-emails:}") String adminEmails) {
    this.users = users; this.encoder = encoder; this.jwt = jwt; this.usage = usage;
    this.adminEmails = new HashSet<>();
    for (String e : adminEmails.split(",")) if (!e.isBlank()) this.adminEmails.add(e.trim().toLowerCase(Locale.ROOT));
  }

  @Transactional
  public AuthResponse register(RegisterRequest r) {
    String email = r.email().trim().toLowerCase(Locale.ROOT);
    if (users.existsByEmailIgnoreCase(email)) throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists");
    User u = new User();
    u.setEmail(email);
    u.setPasswordHash(encoder.encode(r.password()));
    u.setDisplayName(r.displayName().trim());
    u.setRole(adminEmails.contains(email) ? Role.ADMIN : Role.USER);
    users.save(u);
    return new AuthResponse(jwt.issue(u.getId(), u.getRole()), Views.user(u));
  }

  @Transactional(readOnly = true)
  public AuthResponse login(LoginRequest r) {
    User u = users.findByEmailIgnoreCase(r.email().trim())
        .filter(x -> encoder.matches(r.password(), x.getPasswordHash()))
        .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Wrong email or password"));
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
