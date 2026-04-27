package oogasalad.server.http;

import io.javalin.http.Context;
import io.javalin.http.UnauthorizedResponse;
import java.util.Optional;
import oogasalad.server.auth.AuthService;
import oogasalad.server.users.User;

/**
 * Javalin {@code before} handler that enforces a valid {@code Authorization: Bearer <token>}
 * header. On success the authenticated {@link User} is stored as a request attribute under
 * {@value #CURRENT_USER}; on failure it throws {@link UnauthorizedResponse} so the registered
 * exception handler can emit a standard {@link ApiError} body.
 *
 * @author Andrew Li
 */
public final class AuthFilter {

  public static final String CURRENT_USER = "currentUser";

  private static final String BEARER_PREFIX = "Bearer ";

  private final AuthService auth;

  public AuthFilter(AuthService auth) {
    this.auth = auth;
  }

  public void handle(Context ctx) {
    Optional<String> token = extractBearerToken(ctx.header("Authorization"));
    if (token.isEmpty()) {
      throw new UnauthorizedResponse("missing bearer token");
    }
    Optional<User> user = auth.resolveUser(token.get());
    if (user.isEmpty()) {
      throw new UnauthorizedResponse("invalid or expired token");
    }
    ctx.attribute(CURRENT_USER, user.get());
  }

  public static User currentUser(Context ctx) {
    Object attr = ctx.attribute(CURRENT_USER);
    if (!(attr instanceof User u)) {
      throw new IllegalStateException("AuthFilter did not populate current user");
    }
    return u;
  }

  private static Optional<String> extractBearerToken(String header) {
    if (header == null || !header.startsWith(BEARER_PREFIX)) {
      return Optional.empty();
    }
    String token = header.substring(BEARER_PREFIX.length()).trim();
    return token.isEmpty() ? Optional.empty() : Optional.of(token);
  }
}
