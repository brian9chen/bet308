package oogasalad.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import oogasalad.net.ApiModels.MeResponse;
import org.junit.jupiter.api.Test;

class GameServerClientTest {

  @Test
  void getMe_Http200WithMeJson_parsesMeAndChipBalance() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext("/me", ex -> {
      String body =
          "{\"userId\":1,\"email\":\"a@b.c\",\"displayName\":\"Alice\",\"language\":\"en\","
              + "\"avatarId\":\"default\",\"chipBalance\":250}";
      byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
      ex.getResponseHeaders().add("Content-Type", "application/json");
      ex.sendResponseHeaders(200, bytes.length);
      try (OutputStream os = ex.getResponseBody()) {
        os.write(bytes);
      }
    });
    server.start();
    try {
      int port = server.getAddress().getPort();
      GameServerClient client = new GameServerClient("http://127.0.0.1:" + port);
      MeResponse me = client.getMe("any-token");
      assertEquals(1L, me.userId());
      assertEquals(250L, me.chipBalance());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void getMe_Http401WithErrorJson_throwsApiException() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext("/me", ex -> {
      String body = "{\"error\":\"unauthorized\",\"message\":\"bad token\"}";
      byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
      ex.getResponseHeaders().add("Content-Type", "application/json");
      ex.sendResponseHeaders(401, bytes.length);
      try (OutputStream os = ex.getResponseBody()) {
        os.write(bytes);
      }
    });
    server.start();
    try {
      int port = server.getAddress().getPort();
      GameServerClient client = new GameServerClient("http://127.0.0.1:" + port);
      ApiException ex = assertThrows(ApiException.class, () -> client.getMe("x"));
      assertEquals(401, ex.statusCode());
      assertEquals("unauthorized", ex.errorCode());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void createRoom_Http201WithRoomJson_parsesRoomIdGameTypeAndMaxPlayers() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext("/rooms", ex -> {
      if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
        ex.sendResponseHeaders(405, -1);
        ex.close();
        return;
      }
      String body =
          "{\"roomId\":\"550e8400-e29b-41d4-a716-446655440000\","
              + "\"gameType\":\"uno\",\"maxPlayers\":4}";
      byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
      ex.getResponseHeaders().add("Content-Type", "application/json");
      ex.sendResponseHeaders(201, bytes.length);
      try (OutputStream os = ex.getResponseBody()) {
        os.write(bytes);
      }
    });
    server.start();
    try {
      int port = server.getAddress().getPort();
      GameServerClient client = new GameServerClient("http://127.0.0.1:" + port);
      GameServerClient.CreateRoomResponse res = client.createRoom("poker", 2, Map.of());
      assertEquals("550e8400-e29b-41d4-a716-446655440000", res.roomId());
      assertEquals("uno", res.gameType());
      assertEquals(4, res.maxPlayers());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void createRoom_Http201WithNonJsonBody_throwsApiException() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext("/rooms", ex -> {
      byte[] bytes = "not-json".getBytes(StandardCharsets.UTF_8);
      ex.getResponseHeaders().add("Content-Type", "application/json");
      ex.sendResponseHeaders(201, bytes.length);
      try (OutputStream os = ex.getResponseBody()) {
        os.write(bytes);
      }
    });
    server.start();
    try {
      int port = server.getAddress().getPort();
      GameServerClient client = new GameServerClient("http://127.0.0.1:" + port);
      ApiException ex =
          assertThrows(ApiException.class, () -> client.createRoom("poker", 2, Map.of()));
      assertEquals(201, ex.statusCode());
      assertEquals("invalid_response", ex.errorCode());
    } finally {
      server.stop(0);
    }
  }
}
