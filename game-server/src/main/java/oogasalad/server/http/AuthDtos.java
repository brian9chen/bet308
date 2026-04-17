package oogasalad.server.http;

import java.time.Instant;
import oogasalad.server.users.User;

/**
 * Wire types for the auth endpoints. Kept as simple records / nested types so Gson handles them
 * without custom adapters. {@link AuthResponse} is identical for register and login so clients
 * can treat both flows the same way.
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

  public record MeResponse(long userId, String email, String displayName) {

    public static MeResponse of(User user) {
      return new MeResponse(user.id(), user.email(), user.displayName());
    }
  }
}
