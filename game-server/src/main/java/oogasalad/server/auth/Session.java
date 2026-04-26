package oogasalad.server.auth;

import java.time.Instant;

/**
 * A session row as persisted in {@code sessions}. Only the hash of the issued token is stored;
 * the raw token itself is returned to the client at creation time and never recoverable later.
 *
 * @author Andrew Li
 */
public record Session(String tokenHash, long userId, Instant createdAt, Instant expiresAt) {
}
