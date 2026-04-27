package oogasalad.server.auth;

import at.favre.lib.crypto.bcrypt.BCrypt;

/**
 * Thin wrapper around bcrypt. Cost 12 is the common 2025-era default; bcrypt output is
 * self-describing so the verify side does not need to know the cost used at hash time.
 *
 * @author Andrew Li
 */
public final class PasswordHasher {

  private static final int COST = 12;

  private PasswordHasher() {
  }

  public static String hash(String rawPassword) {
    if (rawPassword == null) {
      throw new IllegalArgumentException("password is required");
    }
    return BCrypt.withDefaults().hashToString(COST, rawPassword.toCharArray());
  }

  public static boolean verify(String rawPassword, String storedHash) {
    if (rawPassword == null || storedHash == null || storedHash.isBlank()) {
      return false;
    }
    BCrypt.Result result = BCrypt.verifyer().verify(rawPassword.toCharArray(), storedHash);
    return result.verified;
  }
}
