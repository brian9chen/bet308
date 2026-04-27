package oogasalad.net;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import oogasalad.net.ApiModels.AuthResponse;
import oogasalad.net.ApiModels.LoginRequest;
import oogasalad.net.ApiModels.MeResponse;
import oogasalad.net.ApiModels.PatchMeRequest;
import oogasalad.net.ApiModels.RegisterRequest;
import oogasalad.net.ApiModels.SaveListResponse;
import oogasalad.net.ApiModels.SaveResponse;
import oogasalad.net.ApiModels.SaveWriteRequest;

/**
 * Thin HTTP client for the game server: auth, profile, cloud saves, and {@code POST /rooms} for
 * multiplayer. Uses the JDK {@link HttpClient} and Gson; intended to be called from JavaFX via
 * {@code runAsync} / app threads, not from the render thread for long calls (callers should use
 * {@link javafx.concurrent.Task} or an executor where appropriate).
 *
 * @author Brian Chen
 * @author Andrew Li
 */
public final class GameServerClient {

  private static final int CONNECT_TIMEOUT_SECONDS = 10;
  private static final int DEFAULT_HTTP_TIMEOUT_SECONDS = 30;
  private static final int LONG_HTTP_TIMEOUT_SECONDS = 60;
  private static final int CREATE_ROOM_TIMEOUT_SECONDS = 15;
  private static final int ABBREVIATE_ERROR_BODY_MAX_CHARS = 200;
  /** Transport / client-side I/O status when the JDK client throws. */
  private static final int IO_ERROR_STATUS = -1;

  private static final Gson GSON = new GsonBuilder()
      .serializeNulls()
      .registerTypeAdapter(Instant.class, new InstantAdapter())
      .create();

  private final HttpClient http = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS))
      .build();
  private final String baseUrl;

  /**
   * @param baseUrl server root, with or without a trailing slash (e.g. {@code http://localhost:8080})
   */
  public GameServerClient(String baseUrl) {
    this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
  }

  /** Client pointed at {@link ClientSettings#serverBaseUrl()}. */
  public static GameServerClient fromSettings() {
    return new GameServerClient(ClientSettings.serverBaseUrl());
  }

  public String baseUrl() {
    return baseUrl;
  }

  public AuthResponse register(RegisterRequest req) {
    return postJson("/auth/register", req, AuthResponse.class, HttpStatus.CREATED);
  }

  public AuthResponse login(LoginRequest req) {
    return postJson("/auth/login", req, AuthResponse.class, HttpStatus.OK);
  }

  public MeResponse getMe(String bearerToken) {
    return getJson("/me", bearerToken, MeResponse.class, HttpStatus.OK);
  }

  public MeResponse patchMe(String bearerToken, PatchMeRequest body) {
    return patchJson("/me", body, bearerToken, MeResponse.class, HttpStatus.OK);
  }

  public SaveListResponse listSaves(String bearerToken) {
    return getJson("/games", bearerToken, SaveListResponse.class, HttpStatus.OK);
  }

  public SaveResponse createSave(String bearerToken, SaveWriteRequest body) {
    return postJsonAuth("/games", body, bearerToken, SaveResponse.class, HttpStatus.CREATED);
  }

  public SaveResponse getSave(String bearerToken, long id) {
    return getJson("/games/" + id, bearerToken, SaveResponse.class, HttpStatus.OK);
  }

  public SaveResponse updateSave(String bearerToken, long id, SaveWriteRequest body) {
    return putJson("/games/" + id, body, bearerToken, SaveResponse.class, HttpStatus.OK);
  }

  public void deleteSave(String bearerToken, long id) {
    delete("/games/" + id, bearerToken, HttpStatus.NO_CONTENT);
  }

  /**
   * Allocates a new multiplayer room (no auth required). POSTs to {@code /rooms} with {@code
   * gameType}, {@code maxPlayers}, and optional rule {@code params}.
   *
   * @param gameType server-recognized kind, e.g. {@code poker} or {@code uno}
   * @param maxPlayers table size the host requested (server clamps to 2–8)
   * @param params optional numeric/rule overrides (stored for future server use; may be empty)
   */
  public CreateRoomResponse createRoom(
      String gameType, int maxPlayers, Map<String, Object> params) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("gameType", gameType);
    body.put("maxPlayers", maxPlayers);
    body.put("params", params != null ? params : Map.of());
    HttpRequest req =
        HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/rooms"))
            .timeout(Duration.ofSeconds(CREATE_ROOM_TIMEOUT_SECONDS))
            .header("Content-Type", "application/json")
            .POST(
                HttpRequest.BodyPublishers.ofString(
                    GSON.toJson(body), StandardCharsets.UTF_8))
            .build();
    try {
      HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
      if (res.statusCode() != HttpStatus.CREATED) {
        throw parseError(res.statusCode(), res.body());
      }
      String raw = res.body() == null ? "" : res.body();
      JsonObject o;
      try {
        o = JsonParser.parseString(raw).getAsJsonObject();
      } catch (RuntimeException parseEx) {
        throw new ApiException(
            HttpStatus.CREATED, "invalid_response", "expected JSON with roomId, got: " + abbreviate(raw));
      }
      if (!o.has("roomId") || o.get("roomId").isJsonNull()) {
        throw new ApiException(
            HttpStatus.CREATED, "invalid_response", "missing roomId in response");
      }
      String rid = o.get("roomId").getAsString();
      String gt =
          o.has("gameType") && !o.get("gameType").isJsonNull()
              ? o.get("gameType").getAsString()
              : gameType;
      int mp =
          o.has("maxPlayers") && !o.get("maxPlayers").isJsonNull()
              ? o.get("maxPlayers").getAsInt()
              : maxPlayers;
      return new CreateRoomResponse(rid, gt, mp);
    } catch (IOException | InterruptedException e) {
      if (e instanceof InterruptedException) {
        Thread.currentThread().interrupt();
      }
      String detail = e.getClass().getSimpleName() + ": " + e.getMessage();
      Throwable cause = e.getCause();
      if (cause != null) {
        detail += " caused by " + cause.getClass().getSimpleName() + ": " + cause.getMessage();
      }
      throw new ApiException(IO_ERROR_STATUS, "io_error", detail);
    }
  }

  public record CreateRoomResponse(String roomId, String gameType, int maxPlayers) {}

  private <T> T postJson(String path, Object body, Class<T> type, int expect) {
    HttpRequest req = HttpRequest.newBuilder()
        .uri(URI.create(baseUrl + path))
        .timeout(Duration.ofSeconds(DEFAULT_HTTP_TIMEOUT_SECONDS))
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(body), StandardCharsets.UTF_8))
        .build();
    return send(req, type, expect);
  }

  private <T> T postJsonAuth(String path, Object body, String token, Class<T> type, int expect) {
    HttpRequest req = HttpRequest.newBuilder()
        .uri(URI.create(baseUrl + path))
        .timeout(Duration.ofSeconds(LONG_HTTP_TIMEOUT_SECONDS))
        .header("Content-Type", "application/json")
        .header("Authorization", "Bearer " + token)
        .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(body), StandardCharsets.UTF_8))
        .build();
    return send(req, type, expect);
  }

  private <T> T patchJson(String path, Object body, String token, Class<T> type, int expect) {
    HttpRequest req = HttpRequest.newBuilder()
        .uri(URI.create(baseUrl + path))
        .timeout(Duration.ofSeconds(DEFAULT_HTTP_TIMEOUT_SECONDS))
        .header("Content-Type", "application/json")
        .header("Authorization", "Bearer " + token)
        .method("PATCH", HttpRequest.BodyPublishers.ofString(GSON.toJson(body), StandardCharsets.UTF_8))
        .build();
    return send(req, type, expect);
  }

  private <T> T putJson(String path, Object body, String token, Class<T> type, int expect) {
    HttpRequest req = HttpRequest.newBuilder()
        .uri(URI.create(baseUrl + path))
        .timeout(Duration.ofSeconds(LONG_HTTP_TIMEOUT_SECONDS))
        .header("Content-Type", "application/json")
        .header("Authorization", "Bearer " + token)
        .PUT(HttpRequest.BodyPublishers.ofString(GSON.toJson(body), StandardCharsets.UTF_8))
        .build();
    return send(req, type, expect);
  }

  private <T> T getJson(String path, String token, Class<T> type, int expect) {
    HttpRequest.Builder b = HttpRequest.newBuilder()
        .uri(URI.create(baseUrl + path))
        .timeout(Duration.ofSeconds(DEFAULT_HTTP_TIMEOUT_SECONDS))
        .GET();
    if (token != null) {
      b.header("Authorization", "Bearer " + token);
    }
    return send(b.build(), type, expect);
  }

  private void delete(String path, String token, int expect) {
    HttpRequest req = HttpRequest.newBuilder()
        .uri(URI.create(baseUrl + path))
        .timeout(Duration.ofSeconds(DEFAULT_HTTP_TIMEOUT_SECONDS))
        .header("Authorization", "Bearer " + token)
        .DELETE()
        .build();
    try {
      HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
      if (res.statusCode() == expect) {
        return;
      }
      throw parseError(res.statusCode(), res.body());
    } catch (IOException | InterruptedException e) {
      throw asApiIoError(e);
    }
  }

  private <T> T send(HttpRequest req, Class<T> type, int expect) {
    try {
      HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
      if (res.statusCode() == expect) {
        return GSON.fromJson(res.body(), type);
      }
      throw parseError(res.statusCode(), res.body());
    } catch (IOException | InterruptedException e) {
      throw asApiIoError(e);
    }
  }

  /**
   * Wraps a transport exception in {@link ApiException}, preserving thread interrupt status only
   * when the cause was {@link InterruptedException}.
   */
  private static ApiException asApiIoError(Exception e) {
    if (e instanceof InterruptedException) {
      Thread.currentThread().interrupt();
    }
    return new ApiException(IO_ERROR_STATUS, "io_error", e.getMessage());
  }

  private static String abbreviate(String s) {
    if (s.length() <= ABBREVIATE_ERROR_BODY_MAX_CHARS) {
      return s;
    }
    return s.substring(0, ABBREVIATE_ERROR_BODY_MAX_CHARS) + "...";
  }

  private static ApiException parseError(int status, String body) {
    String code = "http_error";
    String msg = body;
    try {
      JsonObject o = JsonParser.parseString(body).getAsJsonObject();
      if (o.has("error")) {
        code = o.get("error").getAsString();
      }
      if (o.has("message")) {
        msg = o.get("message").getAsString();
      }
    } catch (RuntimeException ignored) {
    }
    return new ApiException(status, code, msg);
  }

  private static final class InstantAdapter extends TypeAdapter<Instant> {
    @Override
    public void write(JsonWriter out, Instant value) throws IOException {
      if (value == null) {
        out.nullValue();
      } else {
        out.value(value.toString());
      }
    }

    @Override
    public Instant read(JsonReader in) throws IOException {
      if (in.peek() == JsonToken.NULL) {
        in.nextNull();
        return null;
      }
      return Instant.parse(in.nextString());
    }
  }
}
