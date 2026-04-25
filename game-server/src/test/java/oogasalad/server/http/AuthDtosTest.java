package oogasalad.server.http;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import oogasalad.server.users.User;
import org.junit.jupiter.api.Test;

class AuthDtosTest {

  @Test
  void authResponse_of_mapsUserAndTokenFields() {
    Instant exp = Instant.parse("2030-06-01T12:00:00Z");
    User user =
        new User(
            42L,
            "u@e.x",
            "Display",
            "hash",
            Instant.EPOCH,
            "en",
            "default",
            100L);
    AuthDtos.AuthResponse r = AuthDtos.AuthResponse.of(user, "raw-jwt", exp);
    assertEquals(42L, r.userId());
    assertEquals("u@e.x", r.email());
    assertEquals("Display", r.displayName());
    assertEquals("raw-jwt", r.token());
    assertEquals(exp, r.expiresAt());
  }

  @Test
  void meResponse_of_mapsProfileFields() {
    User user =
        new User(
            7L,
            "a@b.c",
            "Alice",
            "hash",
            Instant.EPOCH,
            "es",
            "fox",
            250L);
    AuthDtos.MeResponse m = AuthDtos.MeResponse.of(user);
    assertEquals(7L, m.userId());
    assertEquals("es", m.language());
    assertEquals("fox", m.avatarId());
    assertEquals(250L, m.chipBalance());
  }
}
