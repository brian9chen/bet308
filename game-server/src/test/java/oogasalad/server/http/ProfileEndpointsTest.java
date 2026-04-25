package oogasalad.server.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gson.JsonObject;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;
import oogasalad.server.ServerConfig;
import oogasalad.server.TestConfigs;
import oogasalad.server.users.ProfileCatalog;
import org.junit.jupiter.api.Test;

/**
 * End-to-end coverage for {@code PATCH /me}. Each test boots a real {@link GameServerApp} against
 * an isolated H2 database, registers an account to obtain a bearer token, and then drives the
 * profile endpoint with live HTTP so the filter, JSON plumbing, validation, and persistence are
 * all exercised together.
 */
class ProfileEndpointsTest {

  private static final String EMAIL = "carol@example.com";
  private static final String NAME = "Carol";
  private static final String PASSWORD = "hunter2hunter2";

  @Test
  void getMe_NewlyRegisteredUser_ReturnsCatalogDefaultProfile() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());
      String token = register(http);

      JsonObject me = http.parse(http.get("/me", token), JsonObject.class);
      assertEquals(ProfileCatalog.DEFAULT_LANGUAGE, me.get("language").getAsString());
      assertEquals(ProfileCatalog.DEFAULT_AVATAR_ID, me.get("avatarId").getAsString());
      assertEquals(1000L, me.get("chipBalance").getAsLong());
    }
  }

  @Test
  void patchGetMe_FullFieldUpdate_ReflectsInPatchBodyAndGetMe() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());
      String token = register(http);

      HttpResponse<String> patch = http.patchJson("/me",
          Map.of("language", "es", "avatarId", "fox", "chipBalance", 250), token);
      assertEquals(200, patch.statusCode(), patch.body());

      JsonObject patchBody = http.parse(patch, JsonObject.class);
      assertEquals("es", patchBody.get("language").getAsString());
      assertEquals("fox", patchBody.get("avatarId").getAsString());
      assertEquals(250L, patchBody.get("chipBalance").getAsLong());

      JsonObject me = http.parse(http.get("/me", token), JsonObject.class);
      assertEquals("es", me.get("language").getAsString());
      assertEquals("fox", me.get("avatarId").getAsString());
      assertEquals(250L, me.get("chipBalance").getAsLong());
    }
  }

  @Test
  void patchGetMe_PartialAvatarUpdate_KeepsLanguageAndChipBalance() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());
      String token = register(http);

      assertEquals(200, http.patchJson("/me",
          Map.of("language", "es", "avatarId", "owl", "chipBalance", 100), token).statusCode());

      // Only update the avatar; language and chip balance must remain untouched.
      Map<String, Object> partial = new HashMap<>();
      partial.put("avatarId", "panda");
      HttpResponse<String> res = http.patchJson("/me", partial, token);
      assertEquals(200, res.statusCode(), res.body());

      JsonObject me = http.parse(http.get("/me", token), JsonObject.class);
      assertEquals("es", me.get("language").getAsString());
      assertEquals("panda", me.get("avatarId").getAsString());
      assertEquals(100L, me.get("chipBalance").getAsLong());
    }
  }

  @Test
  void patchMe_UnsupportedLanguage_Returns400AndPreservesDefaults() throws Exception {
    assertInvalidInput(Map.of("language", "xx"));
  }

  @Test
  void patchMe_UnknownAvatarId_Returns400AndPreservesDefaults() throws Exception {
    assertInvalidInput(Map.of("avatarId", "definitely-not-a-real-avatar"));
  }

  @Test
  void patchMe_NegativeChipBalance_Returns400AndPreservesDefaults() throws Exception {
    assertInvalidInput(Map.of("chipBalance", -1));
  }

  @Test
  void patchMe_MissingOrInvalidToken_Returns401() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());

      HttpResponse<String> noAuth = http.patchJson("/me", Map.of("language", "es"), null);
      assertEquals(401, noAuth.statusCode(), noAuth.body());

      HttpResponse<String> bogus = http.patchJson("/me", Map.of("language", "es"), "not-a-token");
      assertEquals(401, bogus.statusCode(), bogus.body());
      JsonObject body = http.parse(bogus, JsonObject.class);
      assertEquals("unauthorized", body.get("error").getAsString());
    }
  }

  private void assertInvalidInput(Map<String, Object> badPatch) throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());
      String token = register(http);

      HttpResponse<String> res = http.patchJson("/me", badPatch, token);
      assertEquals(400, res.statusCode(), res.body());
      JsonObject body = http.parse(res, JsonObject.class);
      assertEquals("invalid_input", body.get("error").getAsString());

      // Profile must be unchanged after a rejected patch.
      JsonObject me = http.parse(http.get("/me", token), JsonObject.class);
      assertEquals(ProfileCatalog.DEFAULT_LANGUAGE, me.get("language").getAsString());
      assertEquals(ProfileCatalog.DEFAULT_AVATAR_ID, me.get("avatarId").getAsString());
      assertEquals(1000L, me.get("chipBalance").getAsLong());
    }
  }

  private static String register(TestHttpClient http) throws Exception {
    HttpResponse<String> reg = http.postJson("/auth/register",
        Map.of("email", EMAIL, "displayName", NAME, "password", PASSWORD));
    assertEquals(201, reg.statusCode(), reg.body());
    JsonObject body = http.parse(reg, JsonObject.class);
    String token = body.get("token").getAsString();
    assertNotNull(token);
    return token;
  }
}
