package oogasalad.server.multiplayer;

import io.javalin.websocket.WsContext;
import io.javalin.websocket.WsMessageContext;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.util.ResourcePaths;

/**
 * Registers room configs from HTTP and serves {@link GameRoom} instances for WebSocket paths.
 *
 * @author Brian Chen
 */
public final class GameRoomManager {

  private static final String POKER_NETWORK = "data/games/network/poker_network.json";
  private static final String UNO_NETWORK = "data/games/network/uno_network.json";

  private final ConcurrentHashMap<String, RoomConfig> configs = new ConcurrentHashMap<>();
  private final ConcurrentHashMap<String, GameRoom> rooms = new ConcurrentHashMap<>();
  private final ConcurrentHashMap<String, GameDefinition> definitionCache =
      new ConcurrentHashMap<>();

  /**
   * Registers a room for WebSocket joins; called from {@code POST /rooms} after a new id is minted.
   *
   * @param config immutable host settings including {@code roomId}
   */
  public void registerRoom(RoomConfig config) {
    Objects.requireNonNull(config, "config");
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
  }

  public void onMessage(WsMessageContext ctx, String roomIdRaw, String message) {
    String rid = roomIdRaw.trim();
    RoomConfig cfg = configs.get(rid);
    if (cfg == null) {
      GameRoom.sendUnknownRoom(ctx);
      return;
    }
    GameRoom room =
        rooms.computeIfAbsent(rid, k -> new GameRoom(k, this, configs.get(k)));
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
              String path = "uno".equals(gt) ? UNO_NETWORK : POKER_NETWORK;
              Path p = ResourcePaths.resolveDataPrefixPath(path);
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
}
