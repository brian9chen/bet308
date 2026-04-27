package oogasalad.server.http;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import io.javalin.http.Context;
import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import oogasalad.net.NetworkGameRegistry;
import oogasalad.server.multiplayer.GameRoomManager;
import oogasalad.model.constants.GameDefaults;
import oogasalad.net.HttpStatus;
import oogasalad.server.multiplayer.RoomConfig;

/**
 * Allocates multiplayer room ids, registers them with {@link GameRoomManager}, and echoes
 * requested configuration.
 *
 * @author Brian Chen
 */
public final class RoomController {

  private static final Logger LOG = Logger.getLogger(RoomController.class.getName());

  private static final int MIN_PLAYERS = GameDefaults.MIN_PLAYERS;
  private static final int MAX_PLAYERS = GameDefaults.DEFAULT_MAX_PLAYERS;
  private static final Gson GSON = new Gson();
  private static final Type MAP_STRING_OBJECT = new TypeToken<Map<String, Object>>() {}.getType();

  private final GameRoomManager roomManager;

  public RoomController(GameRoomManager roomManager) {
    this.roomManager = roomManager;
  }

  /**
   * {@code POST /rooms} — body optional JSON {@code { "gameType": "poker"|"uno", "maxPlayers": 4,
   * "params": { ... } }}. Omitted fields default to {@code poker} and {@code 2}. Returns {@code
   * 201} with {@code roomId}, {@code gameType}, {@code maxPlayers}.
   */
  public void createRoom(Context ctx) {
    String gameType = "poker";
    int maxPlayers = MIN_PLAYERS;
    Map<String, Object> params = Map.of();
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
      if (!NetworkGameRegistry.isSupported(gameType)) {
        throw new JsonIo.BadRequestException(
            "gameType must be one of " + NetworkGameRegistry.supportedGameTypes());
      }
      if (o.has("maxPlayers") && !o.get("maxPlayers").isJsonNull()) {
        try {
          maxPlayers = o.get("maxPlayers").getAsInt();
        } catch (RuntimeException e) {
          throw new JsonIo.BadRequestException("maxPlayers must be a number");
        }
      }
      if (o.has("params") && o.get("params").isJsonObject()) {
        Map<String, Object> parsed = GSON.fromJson(o.get("params"), MAP_STRING_OBJECT);
        params = parsed != null ? parsed : Map.of();
      }
    }
    maxPlayers = Math.max(MIN_PLAYERS, Math.min(MAX_PLAYERS, maxPlayers));
    String id = UUID.randomUUID().toString();
    roomManager.registerRoom(new RoomConfig(id, gameType, maxPlayers, params));
    String xff = ctx.header("X-Forwarded-For");
    LOG.log(
        Level.INFO,
        "[ROOM CREATED]\nroomId={0}\ngameType={1}\nmaxPlayers={2}\nclientIp={3}\nxForwardedFor={4}",
        new Object[] {id, gameType, maxPlayers, ctx.ip(), xff != null && !xff.isBlank() ? xff : "-"});
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("roomId", id);
    body.put("gameType", gameType);
    body.put("maxPlayers", maxPlayers);
    JsonIo.writeJson(ctx, HttpStatus.CREATED, body);
  }
}
