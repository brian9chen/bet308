package oogasalad.server.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.net.http.HttpResponse;
import java.util.Map;
import oogasalad.server.ServerConfig;
import oogasalad.server.TestConfigs;
import org.junit.jupiter.api.Test;

/**
 * End-to-end tests for registration, login, and the protected {@code /me} route. Each test spins
 * up a fresh {@link GameServerApp} against an isolated H2 database, so rows do not leak between
 * tests and no real Postgres is required.
 */
class AuthEndpointsTest {

  private static final String EMAIL = "alice@example.com";
  private static final String NAME = "Alice";
  private static final String PASSWORD = "hunter2hunter2";

  @Test
  void registerLoginGetMe_ValidAccount_Returns201And200WithNewUserDefaults() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());

      HttpResponse<String> reg = http.postJson("/auth/register",
          Map.of("email", EMAIL, "displayName", NAME, "password", PASSWORD));
      assertEquals(201, reg.statusCode(), reg.body());

      JsonObject regJson = http.parse(reg, JsonObject.class);
      long userId = regJson.get("userId").getAsLong();
      String regToken = regJson.get("token").getAsString();
      assertEquals(EMAIL, regJson.get("email").getAsString());
      assertEquals(NAME, regJson.get("displayName").getAsString());
      assertNotNull(regToken);
      assertTrue(regToken.length() >= 20, "token should be a reasonably long opaque string");

      HttpResponse<String> login = http.postJson("/auth/login",
          Map.of("email", EMAIL, "password", PASSWORD));
      assertEquals(200, login.statusCode(), login.body());

      JsonObject loginJson = http.parse(login, JsonObject.class);
      String loginToken = loginJson.get("token").getAsString();
      assertEquals(userId, loginJson.get("userId").getAsLong());
      assertNotEquals(regToken, loginToken,
          "each login should issue a fresh session token, not reuse the previous one");

      HttpResponse<String> me = http.get("/me", loginToken);
      assertEquals(200, me.statusCode(), me.body());
      JsonObject meJson = http.parse(me, JsonObject.class);
      assertEquals(userId, meJson.get("userId").getAsLong());
      assertEquals(EMAIL, meJson.get("email").getAsString());
      assertEquals(NAME, meJson.get("displayName").getAsString());
      assertEquals("en", meJson.get("language").getAsString(),
          "new accounts should default to the English locale");
      assertEquals("default", meJson.get("avatarId").getAsString(),
          "new accounts should default to the preset default avatar");
      assertEquals(1000L, meJson.get("chipBalance").getAsLong(),
          "new accounts should start with 1000 starter chips");
    }
  }

  @Test
  void postAuthLogin_WrongPassword_Returns401InvalidCredentials() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());
      assertEquals(201, http.postJson("/auth/register",
          Map.of("email", EMAIL, "displayName", NAME, "password", PASSWORD)).statusCode());

      HttpResponse<String> res = http.postJson("/auth/login",
          Map.of("email", EMAIL, "password", "this-is-wrong"));
      assertEquals(401, res.statusCode(), res.body());
      JsonObject body = http.parse(res, JsonObject.class);
      assertEquals("invalid_credentials", body.get("error").getAsString());
    }
  }

  @Test
  void postAuthRegister_DuplicateEmailCaseVariant_Returns409() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());
      assertEquals(201, http.postJson("/auth/register",
          Map.of("email", EMAIL, "displayName", NAME, "password", PASSWORD)).statusCode());

      HttpResponse<String> res = http.postJson("/auth/register",
          Map.of("email", EMAIL.toUpperCase(), "displayName", "Other",
              "password", "another-password"));
      assertEquals(409, res.statusCode(), res.body());
      JsonObject body = http.parse(res, JsonObject.class);
      assertEquals("duplicate_email", body.get("error").getAsString());
    }
  }

  @Test
  void postAuthRegister_ShortPasswordOrInvalidEmail_Returns400() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());

      HttpResponse<String> shortPassword = http.postJson("/auth/register",
          Map.of("email", EMAIL, "displayName", NAME, "password", "short"));
      assertEquals(400, shortPassword.statusCode(), shortPassword.body());

      HttpResponse<String> badEmail = http.postJson("/auth/register",
          Map.of("email", "not-an-email", "displayName", NAME, "password", PASSWORD));
      assertEquals(400, badEmail.statusCode(), badEmail.body());
    }
  }

  @Test
  void getMe_MissingOrBogusToken_Returns401() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());

      HttpResponse<String> noAuth = http.get("/me", null);
      assertEquals(401, noAuth.statusCode(), noAuth.body());

      HttpResponse<String> bogus = http.get("/me", "not-a-real-token");
      assertEquals(401, bogus.statusCode(), bogus.body());
      JsonObject body = http.parse(bogus, JsonObject.class);
      assertEquals("unauthorized", body.get("error").getAsString());
    }
  }

  @Test
  void postAuthLogin_UnknownEmail_Returns401InvalidCredentials() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());
      HttpResponse<String> res = http.postJson("/auth/login",
          Map.of("email", "nobody@example.com", "password", "anything"));
      assertEquals(401, res.statusCode(), res.body());
      JsonObject body = http.parse(res, JsonObject.class);
      assertEquals("invalid_credentials", body.get("error").getAsString(),
          "response for unknown email must match the response for a wrong password");
    }
  }
}
