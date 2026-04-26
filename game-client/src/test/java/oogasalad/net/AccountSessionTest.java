package oogasalad.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import oogasalad.net.ApiModels.AuthResponse;
import oogasalad.net.ApiModels.MeResponse;
import org.junit.jupiter.api.Test;

class AccountSessionTest {

  @Test
  void guestSession_HasDefaultLocaleAndIsGuest() {
    AccountSession g = AccountSession.guestSession();
    assertTrue(g.isGuest());
    assertEquals("en", g.languageCode());
    assertEquals("default", g.avatarId());
    assertEquals(0L, g.chipBalance());
    assertEquals(-1L, g.userId());
  }

  @Test
  void fromAuthAndProfile_MapsFields() {
    Instant exp = Instant.parse("2030-01-01T00:00:00Z");
    AuthResponse auth = new AuthResponse(1, "a@b.c", "A", "tok", exp);
    MeResponse me =
        new MeResponse(1, "a@b.c", "A", "fr", "z", 100L);
    AccountSession s = AccountSession.fromAuthAndProfile(auth, me);
    assertFalse(s.isGuest());
    assertEquals("tok", s.token());
    assertEquals(100L, s.chipBalance());
    assertEquals("fr", s.languageCode());
    assertEquals("z", s.avatarId());
  }

  @Test
  void withProfile_ReplacesUserFields_KeepingTokenAndGuestFlag() {
    AccountSession a =
        AccountSession.fromAuthAndProfile(
            new AuthResponse(1, "a@b.c", "A", "tok", Instant.EPOCH),
            new MeResponse(1, "a@b.c", "A", "en", "x", 10L));
    MeResponse updated = new MeResponse(1, "a@b.c", "B", "de", "y", 20L);
    AccountSession b = a.withProfile(updated);
    assertEquals(20L, b.chipBalance());
    assertEquals("B", b.displayName());
    assertEquals("de", b.languageCode());
    assertEquals("y", b.avatarId());
    assertEquals("tok", b.token());
  }
}
