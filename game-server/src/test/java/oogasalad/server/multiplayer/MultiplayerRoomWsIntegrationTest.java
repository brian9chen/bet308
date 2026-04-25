package oogasalad.server.multiplayer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import oogasalad.net.GameWire;
import oogasalad.server.ServerConfig;
import oogasalad.server.TestConfigs;
import oogasalad.server.http.GameServerApp;
import org.junit.jupiter.api.Test;

/**
 * End-to-end WebSocket flow against a live {@link GameServerApp}: join, lobby, start, and room
 * teardown.
 *
 * @author Brian Chen
 */
class MultiplayerRoomWsIntegrationTest {

  private static String createRoom(int port, String gameType, int maxPlayers) throws Exception {
    HttpClient c = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    String body = "{\"gameType\":\"" + gameType + "\",\"maxPlayers\":" + maxPlayers + "}";
    HttpRequest req =
        HttpRequest.newBuilder()
            .uri(URI.create("http://127.0.0.1:" + port + "/rooms"))
            .timeout(Duration.ofSeconds(5))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
            .build();
    HttpResponse<String> res = c.send(req, HttpResponse.BodyHandlers.ofString());
    assertEquals(201, res.statusCode());
    return JsonParser.parseString(res.body()).getAsJsonObject().get("roomId").getAsString();
  }

  private static WebSocket openJoin(
      HttpClient http,
      String wsUrl,
      String displayName,
      List<String> sink,
      CountDownLatch opened) {
    return http.newWebSocketBuilder()
        .buildAsync(
            URI.create(wsUrl),
            new WebSocket.Listener() {
              @Override
              public void onOpen(WebSocket webSocket) {
                String join =
                    "{\"type\":\"join\",\"displayName\":\""
                        + displayName.replace("\"", "\\\"")
                        + "\"}";
                webSocket.sendText(join, true);
                opened.countDown();
                webSocket.request(1);
              }

              @Override
              public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                sink.add(data.toString());
                webSocket.request(1);
                return null;
              }
            })
        .join();
  }

  private static void awaitMessageType(List<String> messages, String type, long timeoutMs)
      throws InterruptedException {
    long end = System.currentTimeMillis() + timeoutMs;
    while (System.currentTimeMillis() < end) {
      if (containsType(messages, type)) {
        return;
      }
      Thread.sleep(40);
    }
    throw new AssertionError("timeout waiting for type=" + type + " messages=" + messages);
  }

  private static boolean containsType(List<String> messages, String type) {
    for (String raw : messages) {
      try {
        String t =
            JsonParser.parseString(raw).getAsJsonObject().get("type").getAsString();
        if (type.equals(t)) {
          return true;
        }
      } catch (RuntimeException ignored) {
      }
    }
    return false;
  }

  @Test
  void wsGameJoin_TwoPokerPlayers_BothReceiveGameStarted() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      int port = app.port();
      String roomId = createRoom(port, "poker", 2);
      String wsUrl = "ws://127.0.0.1:" + port + "/ws/game/" + roomId;
      HttpClient http = HttpClient.newHttpClient();

      List<String> alice = new CopyOnWriteArrayList<>();
      List<String> bob = new CopyOnWriteArrayList<>();
      CountDownLatch aOpen = new CountDownLatch(1);
      CountDownLatch bOpen = new CountDownLatch(1);
      openJoin(http, wsUrl, "Alice", alice, aOpen);
      openJoin(http, wsUrl, "Bob", bob, bOpen);

      assertTrue(aOpen.await(15, TimeUnit.SECONDS));
      assertTrue(bOpen.await(15, TimeUnit.SECONDS));
      awaitMessageType(alice, GameWire.GAME_STARTED, 90_000);
      awaitMessageType(bob, GameWire.GAME_STARTED, 90_000);
    }
  }

  @Test
  void wsGameJoin_OnePlayerDisconnects_PeerReceivesRoomClosed() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      int port = app.port();
      String roomId = createRoom(port, "poker", 2);
      String wsUrl = "ws://127.0.0.1:" + port + "/ws/game/" + roomId;
      HttpClient http = HttpClient.newHttpClient();

      List<String> aMsgs = new CopyOnWriteArrayList<>();
      List<String> bMsgs = new CopyOnWriteArrayList<>();
      CountDownLatch aOpen = new CountDownLatch(1);
      CountDownLatch bOpen = new CountDownLatch(1);
      WebSocket wsA = openJoin(http, wsUrl, "Alpha", aMsgs, aOpen);
      openJoin(http, wsUrl, "Beta", bMsgs, bOpen);

      assertTrue(aOpen.await(15, TimeUnit.SECONDS));
      assertTrue(bOpen.await(15, TimeUnit.SECONDS));
      awaitMessageType(aMsgs, GameWire.GAME_STARTED, 90_000);
      awaitMessageType(bMsgs, GameWire.GAME_STARTED, 90_000);

      wsA.sendClose(WebSocket.NORMAL_CLOSURE, "leave").join();
      awaitMessageType(bMsgs, GameWire.ROOM_CLOSED, 20_000);
    }
  }

  @Test
  void wsGameJoin_UnknownRoomId_ReceivesErrorWithUnknownRoomCode() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      int port = app.port();
      String wsUrl =
          "ws://127.0.0.1:" + port + "/ws/game/00000000-0000-0000-0000-00000000dead";
      HttpClient http = HttpClient.newHttpClient();
      List<String> sink = new CopyOnWriteArrayList<>();
      CountDownLatch opened = new CountDownLatch(1);
      openJoin(http, wsUrl, "Ghost", sink, opened);
      assertTrue(opened.await(15, TimeUnit.SECONDS));
      awaitMessageType(sink, GameWire.ERROR, 10_000);
      JsonObject last = JsonParser.parseString(sink.getLast()).getAsJsonObject();
      assertEquals("unknown_room", last.get("code").getAsString());
    }
  }
}
