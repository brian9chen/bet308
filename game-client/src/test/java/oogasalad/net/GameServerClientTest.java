package oogasalad.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import com.google.gson.JsonParser;
import java.util.Map;
import oogasalad.net.ApiModels.LoginRequest;
import oogasalad.net.ApiModels.MeResponse;
import oogasalad.net.ApiModels.PatchMeRequest;
import oogasalad.net.ApiModels.RegisterRequest;
import oogasalad.net.ApiModels.SaveListResponse;
import oogasalad.net.ApiModels.SaveResponse;
import oogasalad.net.ApiModels.SaveWriteRequest;
import org.junit.jupiter.api.Test;

class GameServerClientTest {

  @Test
  void constructor_StripsTrailingSlash() {
    GameServerClient c = new GameServerClient("http://localhost:8080/");
    assertEquals("http://localhost:8080", c.baseUrl());
  }

  @Test
  void getMe_Http200WithMeJson_ParsesMeAndChipBalance() throws Exception {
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
  void getMe_Http401WithErrorJson_ThrowsApiException() throws Exception {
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
  void createRoom_Http201WithRoomJson_ParsesRoomIdGameTypeAndMaxPlayers() throws Exception {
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
  void createRoom_Http201WithNonJsonBody_ThrowsApiException() throws Exception {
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

  @Test
  void createRoom_Http201WithJsonButMissingRoomId_ThrowsApiException() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext("/rooms", ex -> {
      String body = "{\"gameType\":\"poker\"}";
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
      ApiException ex =
          assertThrows(ApiException.class, () -> client.createRoom("poker", 2, Map.of()));
      assertEquals(201, ex.statusCode());
      assertEquals("invalid_response", ex.errorCode());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void register_Http201_ParsesAuth() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext("/auth/register", ex -> {
      if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
        ex.sendResponseHeaders(405, -1);
        ex.close();
        return;
      }
      String body =
          "{\"userId\":2,\"email\":\"u@e.x\",\"displayName\":\"U\","
              + "\"token\":\"abc\",\"expiresAt\":\"2030-12-01T00:00:00Z\"}";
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
      var res = client.register(new RegisterRequest("u@e.x", "U", "p"));
      assertEquals(2L, res.userId());
      assertEquals("abc", res.token());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void listSaves_Http200_ParsesSaveList() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext("/games", ex -> {
      String body = "{\"quota\":10,\"used\":0,\"saves\":[]}";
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
      SaveListResponse r = client.listSaves("tok");
      assertEquals(10, r.quota());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void deleteSave_Http204_SucceedsWithoutJson() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext("/games/55", ex -> {
      ex.sendResponseHeaders(204, -1);
    });
    server.start();
    try {
      int port = server.getAddress().getPort();
      GameServerClient client = new GameServerClient("http://127.0.0.1:" + port);
      client.deleteSave("tok", 55);
    } finally {
      server.stop(0);
    }
  }

  @Test
  void login_Http200_ParsesAuth() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext("/auth/login", ex -> {
      if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
        ex.sendResponseHeaders(405, -1);
        ex.close();
        return;
      }
      String body =
          "{\"userId\":3,\"email\":\"in@e.x\",\"displayName\":\"In\","
              + "\"token\":\"login-tok\",\"expiresAt\":\"2031-01-01T00:00:00Z\"}";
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
      var res = client.login(new LoginRequest("in@e.x", "secret"));
      assertEquals(3L, res.userId());
      assertEquals("login-tok", res.token());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void createSave_Http201_ParsesSave() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext("/games", ex -> {
      if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
        ex.sendResponseHeaders(405, -1);
        ex.close();
        return;
      }
      String body =
          "{\"id\":7,\"userId\":1,\"name\":\"MyGame\",\"schemaVersion\":1,"
              + "\"payload\":{},\"createdAt\":\"2020-01-01T00:00:00Z\","
              + "\"updatedAt\":\"2020-01-01T00:00:00Z\"}";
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
      SaveWriteRequest req =
          new SaveWriteRequest("MyGame", 1, JsonParser.parseString("{\"k\":1}").getAsJsonObject());
      SaveResponse s = client.createSave("tok", req);
      assertEquals(7L, s.id());
      assertEquals("MyGame", s.name());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void getSave_Http200_ParsesSave() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext("/games/12", ex -> {
      String body =
          "{\"id\":12,\"userId\":1,\"name\":\"G\",\"schemaVersion\":2,"
              + "\"payload\":{},\"createdAt\":\"2021-06-01T12:00:00Z\","
              + "\"updatedAt\":\"2021-06-02T12:00:00Z\"}";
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
      SaveResponse s = client.getSave("tok", 12);
      assertEquals(12L, s.id());
      assertEquals(2, s.schemaVersion());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void updateSave_Http200_ReturnsSave() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext("/games/3", ex -> {
      if (!"PUT".equalsIgnoreCase(ex.getRequestMethod())) {
        ex.sendResponseHeaders(405, -1);
        ex.close();
        return;
      }
      String body =
          "{\"id\":3,\"userId\":1,\"name\":\"Renamed\",\"schemaVersion\":2,"
              + "\"payload\":{},\"createdAt\":\"2021-01-01T00:00:00Z\","
              + "\"updatedAt\":\"2021-01-02T00:00:00Z\"}";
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
      SaveWriteRequest req =
          new SaveWriteRequest("Renamed", 2, JsonParser.parseString("{}").getAsJsonObject());
      SaveResponse s = client.updateSave("tok", 3, req);
      assertEquals("Renamed", s.name());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void deleteSave_WrongStatus_ThrowsApiException() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext("/games/9", ex -> {
      byte[] bytes = "{\"error\":\"gone\",\"message\":\"missing\"}".getBytes(StandardCharsets.UTF_8);
      ex.getResponseHeaders().add("Content-Type", "application/json");
      ex.sendResponseHeaders(410, bytes.length);
      try (OutputStream os = ex.getResponseBody()) {
        os.write(bytes);
      }
    });
    server.start();
    try {
      int port = server.getAddress().getPort();
      GameServerClient client = new GameServerClient("http://127.0.0.1:" + port);
      ApiException ex = assertThrows(ApiException.class, () -> client.deleteSave("tok", 9));
      assertEquals(410, ex.statusCode());
      assertEquals("gone", ex.errorCode());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void patchMe_Http200_UpdatesProfile() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext("/me", ex -> {
      if (!"PATCH".equalsIgnoreCase(ex.getRequestMethod())) {
        ex.sendResponseHeaders(405, -1);
        ex.close();
        return;
      }
      String body =
          "{\"userId\":1,\"email\":\"a@b.c\",\"displayName\":\"A\",\"language\":\"es\","
              + "\"avatarId\":\"av1\",\"chipBalance\":33}";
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
      MeResponse me = client.patchMe("tok", new PatchMeRequest("es", "av1", null));
      assertEquals(33L, me.chipBalance());
      assertEquals("es", me.language());
    } finally {
      server.stop(0);
    }
  }
}
