package com.z.controller;

import com.z.dto.AuthDto.*;
import com.z.security.AuthUser;
import com.z.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  private final AuthService auth;
  public AuthController(AuthService auth) { this.auth = auth; }

  @PostMapping("/google") public AuthResponse google(@Valid @RequestBody GoogleRequest r) { return auth.google(r); }

  @GetMapping("/me") public MeResponse me(@AuthenticationPrincipal AuthUser u) { return auth.me(u.id()); }

  @PutMapping("/me") public MeResponse update(@AuthenticationPrincipal AuthUser u, @Valid @RequestBody UpdateProfileRequest r) {
    return auth.updateProfile(u.id(), r);
  }
}