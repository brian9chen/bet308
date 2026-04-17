package oogasalad.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import oogasalad.net.ApiModels.MeResponse;
import org.junit.jupiter.api.Test;

class GameServerClientTest {

  @Test
  void getMe_parsesSuccessfulResponse() throws Exception {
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
  void getMe_errorResponse_throwsApiException() throws Exception {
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
}
