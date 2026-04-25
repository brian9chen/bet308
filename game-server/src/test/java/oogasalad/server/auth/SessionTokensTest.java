package oogasalad.server.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.regex.Pattern;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

class SessionTokensTest {

  private static final Pattern HEX64 = Pattern.compile("^[0-9a-f]{64}$");

  @Test
  void hash_knownToken_producesDeterministicSha256Hex() {
    String h = SessionTokens.hash("hello-session");
    assertTrue(HEX64.matcher(h).matches());
    assertEquals(h, SessionTokens.hash("hello-session"));
  }

  @RepeatedTest(5)
  void generateRawToken_producesDistinctUrlSafeStrings() {
    String a = SessionTokens.generateRawToken();
    String b = SessionTokens.generateRawToken();
    assertNotEquals(a, b);
    assertTrue(a.length() > 20);
    assertTrue(b.length() > 20);
  }
}
