package com.z.security;

import com.z.enums.Role;
import java.util.UUID;

/** Authenticated principal; controllers take it via @AuthenticationPrincipal. */
public record AuthUser(UUID id, Role role) {}
