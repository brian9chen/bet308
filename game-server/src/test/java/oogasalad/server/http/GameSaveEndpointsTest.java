package oogasalad.server.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.http.HttpResponse;
import java.util.LinkedHashMap;
import java.util.Map;
import oogasalad.server.ServerConfig;
import oogasalad.server.TestConfigs;
import oogasalad.server.saves.GameSaveService;
import org.junit.jupiter.api.Test;

/**
 * End-to-end coverage for the {@code /games} cloud save API. Each test boots a real
 * {@link GameServerApp} against an isolated H2 database so quota and ownership are exercised
 * against real SQL, not a mock.
 */
class GameSaveEndpointsTest {

  private static final String ALICE = "alice-saves@example.com";
  private static final String BOB = "bob-saves@example.com";
  private static final String PASSWORD = "hunter2hunter2";

  @Test
  void postGetListGames_RegisteredUser_CreateListGetRoundTripEchoesPayloadAndQuota() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());
      String token = register(http, ALICE);

      JsonObject payload = complexPayload();
      HttpResponse<String> created = http.postJson("/games", Map.of(
          "name", "demo",
          "schemaVersion", 3,
          "payload", payload), token);
      assertEquals(201, created.statusCode(), created.body());
      JsonObject createdJson = http.parse(created, JsonObject.class);
      long id = createdJson.get("id").getAsLong();
      assertEquals("demo", createdJson.get("name").getAsString());
      assertEquals(3, createdJson.get("schemaVersion").getAsInt());
      assertEquals(payload, createdJson.get("payload").getAsJsonObject(),
          "create response should echo the payload exactly");
      assertNotNull(createdJson.get("createdAt").getAsString());

      JsonObject listed = http.parse(http.get("/games", token), JsonObject.class);
      assertEquals(GameSaveService.SAVE_QUOTA, listed.get("quota").getAsInt());
      assertEquals(1, listed.get("used").getAsInt());
      JsonArray saves = listed.getAsJsonArray("saves");
      assertEquals(1, saves.size());
      assertEquals(id, saves.get(0).getAsJsonObject().get("id").getAsLong());

      JsonObject fetched =
          http.parse(http.get("/games/" + id, token), JsonObject.class);
      assertEquals(id, fetched.get("id").getAsLong());
      assertEquals(payload, fetched.get("payload").getAsJsonObject(),
          "GET /games/{id} should return the exact JSON payload that was stored");
    }
  }

  @Test
  void putGetGames_ExistingSave_UpdateReplacesNameSchemaVersionAndPayload() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());
      String token = register(http, ALICE);

      long id = createSave(http, token, "first", 1, "{\"foo\":1}");

      JsonObject newPayload =
          JsonParser.parseString("{\"grid\":[[9,9],[9,9]],\"turn\":7}").getAsJsonObject();
      HttpResponse<String> put = http.putJson("/games/" + id, Map.of(
          "name", "renamed",
          "schemaVersion", 4,
          "payload", newPayload), token);
      assertEquals(200, put.statusCode(), put.body());

      JsonObject after = http.parse(http.get("/games/" + id, token), JsonObject.class);
      assertEquals("renamed", after.get("name").getAsString());
      assertEquals(4, after.get("schemaVersion").getAsInt());
      assertEquals(newPayload, after.get("payload").getAsJsonObject());
    }
  }

  @Test
  void deletePostGames_QuotaFullThenDeleteFreedSlot_ThirdCreateSucceeds() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());
      String token = register(http, ALICE);

      long first = createSave(http, token, "a", 1, "{}");
      long second = createSave(http, token, "b", 1, "{}");
      assertEquals(409, http.postJson("/games",
          Map.of("name", "c", "schemaVersion", 1,
              "payload", JsonParser.parseString("{}")), token).statusCode(),
          "third create should hit the quota ceiling before we free a slot");

      HttpResponse<String> del = http.delete("/games/" + first, token);
      assertEquals(204, del.statusCode(), del.body());

      HttpResponse<String> missing = http.get("/games/" + first, token);
      assertEquals(404, missing.statusCode(), missing.body());

      HttpResponse<String> third = http.postJson("/games", Map.of(
          "name", "c", "schemaVersion", 1,
          "payload", JsonParser.parseString("{}")), token);
      assertEquals(201, third.statusCode(), third.body());

      JsonObject listed = http.parse(http.get("/games", token), JsonObject.class);
      assertEquals(2, listed.get("used").getAsInt());
      // Second is still there; the freshly created replacement takes the freed slot.
      assertTrue(listed.getAsJsonArray("saves").toString().contains("\"id\":" + second));
    }
  }

  @Test
  void postGames_ThirdCreateAtQuota_Returns409QuotaExceededError() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());
      String token = register(http, ALICE);

      assertEquals(201, http.postJson("/games",
          Map.of("name", "one", "schemaVersion", 1,
              "payload", JsonParser.parseString("{}")), token).statusCode());
      assertEquals(201, http.postJson("/games",
          Map.of("name", "two", "schemaVersion", 1,
              "payload", JsonParser.parseString("{}")), token).statusCode());

      HttpResponse<String> third = http.postJson("/games",
          Map.of("name", "three", "schemaVersion", 1,
              "payload", JsonParser.parseString("{}")), token);
      assertEquals(409, third.statusCode(), third.body());
      JsonObject body = http.parse(third, JsonObject.class);
      assertEquals("quota_exceeded", body.get("error").getAsString());
      assertTrue(body.get("message").getAsString()
              .contains(Integer.toString(GameSaveService.SAVE_QUOTA)),
          "quota error message should mention the configured limit");
    }
  }

  @Test
  void getPutDeleteGames_OtherUserToken_CannotReadModifyOrDeleteAndOwnerDataUnchanged() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());
      String aliceToken = register(http, ALICE);
      String bobToken = register(http, BOB);

      long aliceSaveId = createSave(http, aliceToken, "secret", 1, "{\"owner\":\"alice\"}");

      JsonObject bobList = http.parse(http.get("/games", bobToken), JsonObject.class);
      assertEquals(0, bobList.get("used").getAsInt(),
          "Bob should not see any saves");

      assertEquals(404, http.get("/games/" + aliceSaveId, bobToken).statusCode(),
          "Bob should not be able to read Alice's save");

      HttpResponse<String> putRes = http.putJson("/games/" + aliceSaveId, Map.of(
          "name", "hijacked",
          "schemaVersion", 2,
          "payload", JsonParser.parseString("{\"owner\":\"bob\"}")), bobToken);
      assertEquals(404, putRes.statusCode(), putRes.body());

      assertEquals(404, http.delete("/games/" + aliceSaveId, bobToken).statusCode(),
          "Bob should not be able to delete Alice's save");

      JsonObject stillThere =
          http.parse(http.get("/games/" + aliceSaveId, aliceToken), JsonObject.class);
      assertEquals("secret", stillThere.get("name").getAsString(),
          "Alice's save must be untouched by Bob's attempts");
      assertEquals("alice",
          stillThere.get("payload").getAsJsonObject().get("owner").getAsString());
    }
  }

  @Test
  void postGames_AuthenticatedUser_MalformedOrInvalidJsonReturns400() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());
      String token = register(http, ALICE);

      Map<String, Object> missingName = new LinkedHashMap<>();
      missingName.put("schemaVersion", 1);
      missingName.put("payload", JsonParser.parseString("{}"));
      assertEquals(400, http.postJson("/games", missingName, token).statusCode());

      assertEquals(400, http.postJson("/games",
          Map.of("name", "bad", "schemaVersion", 0,
              "payload", JsonParser.parseString("{}")), token).statusCode(),
          "schemaVersion must be >= 1");

      Map<String, Object> noPayload = new LinkedHashMap<>();
      noPayload.put("name", "bad");
      noPayload.put("schemaVersion", 1);
      assertEquals(400, http.postJson("/games", noPayload, token).statusCode());
    }
  }

  @Test
  void gamesEndpoints_UnauthenticatedListPostGetDelete_Returns401() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      TestHttpClient http = new TestHttpClient(app.port());

      assertEquals(401, http.get("/games", null).statusCode());
      assertEquals(401, http.postJson("/games",
          Map.of("name", "x", "schemaVersion", 1,
              "payload", JsonParser.parseString("{}")), null).statusCode());
      assertEquals(401, http.get("/games/1", null).statusCode());
      assertEquals(401, http.delete("/games/1", null).statusCode());
    }
  }

  private static JsonObject complexPayload() {
    return JsonParser.parseString(
        "{"
            + "\"grid\":[[1,2,3],[4,5,6]],"
            + "\"title\":\"tic tac toe\","
            + "\"settings\":{\"turnLimit\":42,\"allowUndo\":false,\"tags\":[\"foo\",\"bar\"]},"
            + "\"version\":\"1.2.3\""
            + "}").getAsJsonObject();
  }

  private static long createSave(TestHttpClient http, String token, String name, int schemaVersion,
      String payloadJson) throws Exception {
    HttpResponse<String> res = http.postJson("/games", Map.of(
        "name", name,
        "schemaVersion", schemaVersion,
        "payload", JsonParser.parseString(payloadJson)), token);
    assertEquals(201, res.statusCode(), res.body());
    JsonObject body = http.parse(res, JsonObject.class);
    return body.get("id").getAsLong();
  }

  private static String register(TestHttpClient http, String email) throws Exception {
    HttpResponse<String> reg = http.postJson("/auth/register",
        Map.of("email", email, "displayName", email, "password", PASSWORD));
    assertEquals(201, reg.statusCode(), reg.body());
    JsonObject body = http.parse(reg, JsonObject.class);
    String token = body.get("token").getAsString();
    assertNotEquals("", token);
    return token;
  }
}
