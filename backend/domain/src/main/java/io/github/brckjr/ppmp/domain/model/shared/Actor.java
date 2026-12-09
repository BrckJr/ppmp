package io.github.brckjr.ppmp.domain.model.shared;

import io.github.brckjr.ppmp.common.enums.UserRole;

import java.util.Objects;
import java.util.UUID;

/** The authenticated user performing an operation, as taken from the verified session. */
public record Actor(UUID userId, UserRole role) {

  public Actor {
    Objects.requireNonNull(userId, "User id cannot be null");
    role = role == null ? UserRole.USER : role;
  }

  public static Actor user(UUID userId) {
    return new Actor(userId, UserRole.USER);
  }

  public boolean isAdmin() {
    return role == UserRole.ADMIN;
  }
}
