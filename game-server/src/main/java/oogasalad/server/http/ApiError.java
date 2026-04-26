package oogasalad.server.http;

/**
 * Standard JSON error body returned for non-2xx responses.
 *
 * @author Andrew Li
 */
public record ApiError(String error, String message) {

  public static ApiError of(String error, String message) {
    return new ApiError(error, message);
  }
}
