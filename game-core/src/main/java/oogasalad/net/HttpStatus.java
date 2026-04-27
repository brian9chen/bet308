package oogasalad.net;

/**
 * Well-known HTTP response status codes used by the game server and {@code GameServerClient}.
 * Kept in {@code game-core} so the client and server share one definition without a module cycle.
 *
 * @author Brian Chen
 */
public final class HttpStatus {

  public static final int OK = 200;
  public static final int CREATED = 201;
  public static final int NO_CONTENT = 204;
  public static final int BAD_REQUEST = 400;
  public static final int UNAUTHORIZED = 401;
  public static final int NOT_FOUND = 404;
  public static final int CONFLICT = 409;
  public static final int INTERNAL_ERROR = 500;
  public static final int UNAVAILABLE = 503;

  private HttpStatus() {
  }
}
