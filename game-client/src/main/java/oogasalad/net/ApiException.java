package oogasalad.net;

/**
 * Thrown when the game server returns a non-success HTTP status. Carries the API's error code and
 * message when the body matches {@code ApiError} JSON.
 *
 * @author Andrew Li
 */
public final class ApiException extends RuntimeException {

  private final int statusCode;
  private final String errorCode;

  public ApiException(int statusCode, String errorCode, String message) {
    super(message != null ? message : "HTTP " + statusCode);
    this.statusCode = statusCode;
    this.errorCode = errorCode;
  }

  public int statusCode() {
    return statusCode;
  }

  public String errorCode() {
    return errorCode;
  }
}
