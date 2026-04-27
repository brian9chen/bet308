package oogasalad.net;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonNull;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * @author Lydia Jung
 */
class ApiModelsTest {

  @Test
  void authResponse_holdsFields() {
    Instant t = Instant.parse("2026-01-02T03:04:05Z");
    ApiModels.AuthResponse r = new ApiModels.AuthResponse(1L, "a@b.c", "N", "tok", t);
    assertEquals(1L, r.userId());
    assertEquals("a@b.c", r.email());
    assertEquals("N", r.displayName());
    assertEquals("tok", r.token());
    assertEquals(t, r.expiresAt());
  }

  @Test
  void saveListResponse_holdsQuotaAndSaves() {
    Instant now = Instant.now();
    ApiModels.SaveResponse one =
        new ApiModels.SaveResponse(1L, 9L, "n", 1, JsonNull.INSTANCE, now, now);
    ApiModels.SaveListResponse list = new ApiModels.SaveListResponse(10, 1, List.of(one));
    assertEquals(10, list.quota());
    assertEquals(1, list.used());
    assertEquals(1, list.saves().size());
  }
}
