package oogasalad.server.multiplayer;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.javalin.websocket.WsContext;
import io.javalin.websocket.WsMessageContext;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import oogasalad.model.ai.llm.LLMClient;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.net.GameWire;
import oogasalad.net.NetworkGameRegistry;
import oogasalad.util.ResourcePaths;

/**
 * Registers room configs from HTTP and serves {@link GameRoom} instances for WebSocket paths.
 *
 * @author Brian Chen
 * @author Andrew Li
 */
public final class GameRoomManager {

  private static final int WS_LOG_DISPLAY_NAME_MAX = 48;
  private static final int WS_LOG_RAW_SNIPPET_MAX = 120;

  private static final Logger LOG = Logger.getLogger(GameRoomManager.class.getName());

  private final ConcurrentHashMap<String, RoomConfig> configs = new ConcurrentHashMap<>();
  private final ConcurrentHashMap<String, GameRoom> rooms = new ConcurrentHashMap<>();
  private final ConcurrentHashMap<String, GameDefinition> definitionCache =
      new ConcurrentHashMap<>();
  private final LLMClient llmClient;

  /**
   * Creates a room manager with no LLM support for authored game engines.
   */
  public GameRoomManager() {
    this(null);
  }

  /**
   * Creates a room manager with optional LLM support for authored game engines.
   *
   * @param llmClient LLM client used by room engines, or null to use non-LLM fallbacks
   */
  public GameRoomManager(LLMClient llmClient) {
    this.llmClient = llmClient;
  }

  /**
   * Registers a room for WebSocket joins; called from {@code POST /rooms} after a new id is minted.
   *
   * @param config immutable host settings including {@code roomId}
   */
  public void registerRoom(RoomConfig config) {
    Objects.requireNonNull(config, "config");
    LOG.log(
        Level.INFO,
        "[ROOM MANAGER IDs]\ncontext=registerRoom\nmanagerInstance={0}\nconfigsMap={1}",
        new Object[] {System.identityHashCode(this), System.identityHashCode(configs)});
    configs.put(config.roomId(), config);
  }

  /**
   * @return whether this room id was returned from {@code POST /rooms} and not yet torn down
   */
  public boolean hasRegisteredRoom(String roomId) {
    if (roomId == null || roomId.isBlank()) {
      return false;
    }
    return configs.containsKey(roomId.trim());
  }

  void removeRoom(String roomId) {
    if (roomId == null || roomId.isBlank()) {
      return;
    }
    String id = roomId.trim();
    rooms.remove(id);
    configs.remove(id);
    LOG.log(
        Level.INFO,
        "[ROOM REGISTRY CLEARED]\nroomId={0}\nnote=in-memory config and live room instance removed",
        id);
  }

  public void onMessage(WsMessageContext ctx, String roomIdRaw, String message) {
    String rid = roomIdRaw.trim();
    LOG.log(
        Level.INFO,
        "[ROOM MANAGER IDs]\ncontext=onMessage\nroomId={0}\nmanagerInstance={1}\nconfigsMap={2}",
        new Object[] {rid, System.identityHashCode(this), System.identityHashCode(configs)});
    RoomConfig cfg = configs.get(rid);
    if (cfg == null) {
      LOG.log(
          Level.WARNING,
          "[JOIN REQUEST - UNKNOWN ROOM]\nroomId={0}\nclient={1}\nmessageSummary={2}",
          new Object[] {rid, wsClientLabel(ctx), summarizeWsMessage(message)});
      GameRoom.sendUnknownRoom(ctx);
      return;
    }
    GameRoom room =
        rooms.computeIfAbsent(rid, k -> new GameRoom(k, this, configs.get(k), llmClient));
    room.onMessage(ctx, message);
  }

  public void onClose(WsContext ctx, String roomIdRaw) {
    if (roomIdRaw == null || roomIdRaw.isBlank()) {
      return;
    }
    GameRoom room = rooms.get(roomIdRaw.trim());
    if (room != null) {
      room.onClose(ctx);
    }
  }

  /**
   * Base JSON is cached per {@code gameType}; host {@link RoomConfig#params()} are merged per
   * room.
   */
  GameDefinition definitionForRoom(RoomConfig cfg) {
    GameDefinition base =
        definitionCache.computeIfAbsent(
            cfg.gameType(),
            gt -> {
              String rel = NetworkGameRegistry.pathFor(gt)
                  .orElseThrow(() -> new IllegalStateException("Unsupported gameType: " + gt));
              Path p = ResourcePaths.resolveDataPrefixPath(rel);
              if (!Files.isRegularFile(p)) {
                throw new IllegalStateException("Missing game definition: " + p);
              }
              try {
                return new GameDefinitionLoader().load(p);
              } catch (IOException e) {
                throw new IllegalStateException("Failed to load " + p, e);
              }
            });
    return GameDefinitionParamOverrides.withParamDefaults(base, cfg.params());
  }

  private static String wsClientLabel(WsContext ctx) {
    return "sessionId=" + ctx.sessionId() + " host=" + ctx.host();
  }

  /**
   * Short, log-safe summary of the first WS text frame (usually {@link GameWire#JOIN}).
   */
  private static String summarizeWsMessage(String raw) {
    if (raw == null) {
      return "null";
    }
    String trimmed = raw.trim();
    if (trimmed.isEmpty()) {
      return "empty";
    }
    try {
      JsonObject o = JsonParser.parseString(trimmed).getAsJsonObject();
      String type = o.has("type") && !o.get("type").isJsonNull() ? o.get("type").getAsString() : "?";
      if (GameWire.JOIN.equals(type) && o.has("displayName") && !o.get("displayName").isJsonNull()) {
        String dn = o.get("displayName").getAsString().trim();
        if (dn.length() > WS_LOG_DISPLAY_NAME_MAX) {
          dn = dn.substring(0, WS_LOG_DISPLAY_NAME_MAX) + "...";
        }
        return "type=join displayName=" + dn;
      }
      return "type=" + type;
    } catch (RuntimeException e) {
      String snippet = trimmed.length() > WS_LOG_RAW_SNIPPET_MAX
          ? trimmed.substring(0, WS_LOG_RAW_SNIPPET_MAX) + "..."
          : trimmed;
      return "non-json snippet=" + snippet;
    }
  }
}
