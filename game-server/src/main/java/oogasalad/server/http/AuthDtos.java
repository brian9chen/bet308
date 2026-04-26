package oogasalad.server.http;

import java.time.Instant;
import oogasalad.server.users.User;

/**
 * Wire types for the auth and profile endpoints. Kept as simple records / nested types so Gson
 * handles them without custom adapters. {@link AuthResponse} is identical for register and login
 * so clients can treat both flows the same way.
 *
 * @author Andrew Li
 */
public final class AuthDtos {

  private AuthDtos() {
  }

  public record RegisterRequest(String email, String displayName, String password) {
  }

  public record LoginRequest(String email, String password) {
  }

  public record AuthResponse(long userId, String email, String displayName, String token,
                             Instant expiresAt) {

    public static AuthResponse of(User user, String rawToken, Instant expiresAt) {
      return new AuthResponse(user.id(), user.email(), user.displayName(), rawToken, expiresAt);
    }
  }

  /**
   * Response for {@code GET /me} and {@code PATCH /me}. Carries the full profile so clients can
   * re-render after a successful update without a second round-trip.
   */
  public record MeResponse(long userId, String email, String displayName,
                           String language, String avatarId, long chipBalance) {

    public static MeResponse of(User user) {
      return new MeResponse(user.id(), user.email(), user.displayName(),
          user.language(), user.avatarId(), user.chipBalance());
    }
  }

  /**
   * Partial-update payload for {@code PATCH /me}. Any field left {@code null} in the JSON request
   * is treated as "leave unchanged"; {@code chipBalance} is boxed for that reason.
   */
  public record ProfilePatchRequest(String language, String avatarId, Long chipBalance) {
  }
}
