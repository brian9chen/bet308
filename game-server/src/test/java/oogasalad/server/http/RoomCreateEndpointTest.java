package oogasalad.server.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import oogasalad.server.ServerConfig;
import oogasalad.server.TestConfigs;
import org.junit.jupiter.api.Test;

class RoomCreateEndpointTest {

  @Test
  void postRooms_UnoWithMaxPlayers_Returns201WithRoomIdTypeAndSeats() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      HttpClient client = HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(5))
          .build();
      String json = "{\"gameType\":\"uno\",\"maxPlayers\":6}";
      HttpRequest req = HttpRequest.newBuilder()
          .uri(URI.create("http://localhost:" + app.port() + "/rooms"))
          .timeout(Duration.ofSeconds(5))
          .header("Content-Type", "application/json")
          .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
          .build();
      HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
      assertEquals(201, res.statusCode());
      JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
      assertTrue(o.has("roomId") && o.get("roomId").getAsString().length() > 10);
      assertEquals("uno", o.get("gameType").getAsString());
      assertEquals(6, o.get("maxPlayers").getAsInt());
    }
  }

  @Test
  void postRooms_EmptyObjectBody_ReturnsPokerWithTwoMaxPlayers() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      HttpClient client = HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(5))
          .build();
      HttpRequest req = HttpRequest.newBuilder()
          .uri(URI.create("http://localhost:" + app.port() + "/rooms"))
          .timeout(Duration.ofSeconds(5))
          .header("Content-Type", "application/json")
          .POST(HttpRequest.BodyPublishers.ofString("{}", StandardCharsets.UTF_8))
          .build();
      HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
      assertEquals(201, res.statusCode());
      JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
      assertEquals("poker", o.get("gameType").getAsString());
      assertEquals(2, o.get("maxPlayers").getAsInt());
    }
  }

  @Test
  void postPokerRooms_EmptyObjectBody_Returns201WithPokerGameType() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      HttpClient client = HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(5))
          .build();
      HttpRequest req = HttpRequest.newBuilder()
          .uri(URI.create("http://localhost:" + app.port() + "/poker/rooms"))
          .timeout(Duration.ofSeconds(5))
          .header("Content-Type", "application/json")
          .POST(HttpRequest.BodyPublishers.ofString("{}", StandardCharsets.UTF_8))
          .build();
      HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
      assertEquals(201, res.statusCode());
      JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
      assertTrue(o.has("roomId"));
      assertEquals("poker", o.get("gameType").getAsString());
    }
  }
}
