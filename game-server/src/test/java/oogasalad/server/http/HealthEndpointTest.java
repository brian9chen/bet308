package oogasalad.server.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import oogasalad.server.ServerConfig;
import oogasalad.server.TestConfigs;
import org.junit.jupiter.api.Test;

class HealthEndpointTest {

  @Test
  void getHealth_RunningServer_Returns200WithOkStatusAndDbOk() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (GameServerApp app = new GameServerApp(cfg).start()) {
      HttpClient client = HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(5))
          .build();
      HttpRequest req = HttpRequest.newBuilder()
          .uri(URI.create("http://localhost:" + app.port() + "/health"))
          .timeout(Duration.ofSeconds(5))
          .GET()
          .build();

      HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());

      assertEquals(200, res.statusCode());
      assertTrue(res.body().contains("\"status\":\"ok\""), () -> "body was: " + res.body());
      assertTrue(res.body().contains("\"db\":\"ok\""), () -> "body was: " + res.body());
    }
  }
}
