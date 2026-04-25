package oogasalad.server.auth;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PasswordHasherTest {

  @Test
  void hash_PlaintextPassword_ProducesBcryptStringThatVerifies() {
    String raw = "correct horse battery staple";
    String hash = PasswordHasher.hash(raw);

    assertNotEquals(raw, hash);
    assertTrue(hash.startsWith("$2"), "bcrypt hash should begin with a $2 prefix");
    assertTrue(PasswordHasher.verify(raw, hash));
  }

  @Test
  void verify_PasswordNotMatchingHash_ReturnsFalse() {
    String hash = PasswordHasher.hash("abcdefgh");
    assertFalse(PasswordHasher.verify("different", hash));
  }

  @Test
  void verify_NullOrEmptyHashString_ReturnsFalse() {
    assertFalse(PasswordHasher.verify("password", null));
    assertFalse(PasswordHasher.verify("password", ""));
  }

  @Test
  void hash_SamePasswordTwice_DistinctSaltsAndBothVerify() {
    String raw = "same-password";
    String a = PasswordHasher.hash(raw);
    String b = PasswordHasher.hash(raw);
    assertNotEquals(a, b, "bcrypt should use a random salt per call");
    assertTrue(PasswordHasher.verify(raw, a));
    assertTrue(PasswordHasher.verify(raw, b));
  }
}
