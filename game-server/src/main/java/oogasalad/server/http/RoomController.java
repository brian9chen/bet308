package oogasalad.server.http;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.javalin.http.Context;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Allocates multiplayer room ids and echoes requested configuration. Actual per-room rules are
 * applied when clients connect over WebSocket; room state is owned by the WebSocket handler.
 *
 * @author Brian Chen
 */
public final class RoomController {

  private static final int MIN_PLAYERS = 2;
  private static final int MAX_PLAYERS = 8;

  /**
   * {@code POST /rooms} — body optional JSON {@code { "gameType": "poker"|"uno", "maxPlayers": 4,
   * "params": { ... } }}. Omitted fields default to {@code poker} and {@code 2}. Returns {@code
   * 201} with {@code roomId}, {@code gameType}, {@code maxPlayers}.
   */
  public void createRoom(Context ctx) {
    String gameType = "poker";
    int maxPlayers = MIN_PLAYERS;
    String raw = ctx.body();
    if (raw != null && !raw.isBlank()) {
      JsonObject o;
      try {
        o = JsonParser.parseString(raw).getAsJsonObject();
      } catch (RuntimeException e) {
        throw new JsonIo.BadRequestException("invalid JSON body");
      }
      if (o.has("gameType") && !o.get("gameType").isJsonNull()) {
        gameType = o.get("gameType").getAsString().trim().toLowerCase();
        if (gameType.isEmpty()) {
          gameType = "poker";
        }
      }
      if (!gameType.equals("poker") && !gameType.equals("uno")) {
        throw new JsonIo.BadRequestException("gameType must be poker or uno");
      }
      if (o.has("maxPlayers") && !o.get("maxPlayers").isJsonNull()) {
        try {
          maxPlayers = o.get("maxPlayers").getAsInt();
        } catch (RuntimeException e) {
          throw new JsonIo.BadRequestException("maxPlayers must be a number");
        }
      }
    }
    maxPlayers = Math.max(MIN_PLAYERS, Math.min(MAX_PLAYERS, maxPlayers));
    String id = UUID.randomUUID().toString();
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("roomId", id);
    body.put("gameType", gameType);
    body.put("maxPlayers", maxPlayers);
    JsonIo.writeJson(ctx, 201, body);
  }
}
