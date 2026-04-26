package oogasalad.server.users;

import java.time.Instant;

/**
 * Server-side view of a row in {@code users}. Never carries the raw password, only the bcrypt hash
 * that can safely be persisted. Profile fields ({@code language}, {@code avatarId},
 * {@code chipBalance}) live alongside auth fields because they are 1:1 with the account and
 * always loaded together.
 *
 * @author Andrew Li
 */
public record User(
    long id,
    String email,
    String displayName,
    String passwordHash,
    Instant createdAt,
    String language,
    String avatarId,
    long chipBalance) {
}
