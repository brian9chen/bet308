package oogasalad.server.http;

import com.google.gson.Gson;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Small wrapper around {@link HttpClient} for tests: builds JSON requests and parses JSON
 * responses using Gson so tests stay focused on semantics rather than HTTP boilerplate.
 */
final class TestHttpClient {

  private static final Gson GSON = new Gson();

  private final HttpClient http =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
  private final String baseUrl;

  TestHttpClient(int port) {
    this.baseUrl = "http://localhost:" + port;
  }

  HttpResponse<String> postJson(String path, Object body) throws Exception {
    HttpRequest req = HttpRequest.newBuilder()
        .uri(URI.create(baseUrl + path))
        .timeout(Duration.ofSeconds(5))
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(body)))
        .build();
    return http.send(req, HttpResponse.BodyHandlers.ofString());
  }

  HttpResponse<String> patchJson(String path, Object body, String bearerToken) throws Exception {
    return sendJsonBody("PATCH", path, body, bearerToken);
  }

  HttpResponse<String> putJson(String path, Object body, String bearerToken) throws Exception {
    return sendJsonBody("PUT", path, body, bearerToken);
  }

  HttpResponse<String> postJson(String path, Object body, String bearerToken) throws Exception {
    return sendJsonBody("POST", path, body, bearerToken);
  }

  HttpResponse<String> delete(String path, String bearerToken) throws Exception {
    HttpRequest.Builder b = HttpRequest.newBuilder()
        .uri(URI.create(baseUrl + path))
        .timeout(Duration.ofSeconds(5))
        .DELETE();
    if (bearerToken != null) {
      b.header("Authorization", "Bearer " + bearerToken);
    }
    return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
  }

  private HttpResponse<String> sendJsonBody(String method, String path, Object body,
      String bearerToken) throws Exception {
    HttpRequest.Builder b = HttpRequest.newBuilder()
        .uri(URI.create(baseUrl + path))
        .timeout(Duration.ofSeconds(5))
        .header("Content-Type", "application/json")
        .method(method, HttpRequest.BodyPublishers.ofString(GSON.toJson(body)));
    if (bearerToken != null) {
      b.header("Authorization", "Bearer " + bearerToken);
    }
    return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
  }

  HttpResponse<String> get(String path, String bearerToken) throws Exception {
    HttpRequest.Builder b = HttpRequest.newBuilder()
        .uri(URI.create(baseUrl + path))
        .timeout(Duration.ofSeconds(5))
        .GET();
    if (bearerToken != null) {
      b.header("Authorization", "Bearer " + bearerToken);
    }
    return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
  }

  <T> T parse(HttpResponse<String> res, Class<T> type) {
    return GSON.fromJson(res.body(), type);
  }
}
