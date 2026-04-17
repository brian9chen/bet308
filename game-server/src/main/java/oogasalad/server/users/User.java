package oogasalad.server.users;

import java.time.Instant;

/**
 * Server-side view of a row in {@code users}. Never carries the raw password, only the bcrypt hash
 * that can safely be persisted.
 */
public record User(long id, String email, String displayName, String passwordHash, Instant createdAt) {
}
