package oogasalad.server.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Opaque session token generator. The raw token is returned to the client once; only its SHA-256
 * hash is stored, so a leaked DB dump cannot be used directly to impersonate anyone.
 *
 * @author Andrew Li
 */
public final class SessionTokens {

  private static final SecureRandom RNG = new SecureRandom();
  private static final int TOKEN_BYTES = 32;

  private SessionTokens() {
  }

  public static String generateRawToken() {
    byte[] buf = new byte[TOKEN_BYTES];
    RNG.nextBytes(buf);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
  }

  public static String hash(String rawToken) {
    try {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      byte[] digest = md.digest(rawToken.getBytes(StandardCharsets.UTF_8));
      StringBuilder sb = new StringBuilder(digest.length * 2);
      for (byte b : digest) {
        sb.append(String.format("%02x", b));
      }
      return sb.toString();
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 unavailable", e);
    }
  }
}
