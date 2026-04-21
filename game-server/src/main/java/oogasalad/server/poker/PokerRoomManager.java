package oogasalad.server.poker;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.util.ResourcePaths;

/** Creates and caches authoritative heads-up poker rooms. */
public final class PokerRoomManager {

  private static final String POKER_NETWORK_PATH = "data/games/default/poker_network_heads_up.json";

  private final ConcurrentHashMap<String, PokerRoom> rooms = new ConcurrentHashMap<>();
  private volatile GameDefinition pokerDefinition;

  public PokerRoom getOrCreate(String roomId) {
    String id = Objects.requireNonNull(roomId, "roomId").trim();
    if (id.isEmpty()) {
      throw new IllegalArgumentException("roomId");
    }
    return rooms.computeIfAbsent(id, rid -> new PokerRoom(rid, this));
  }

  public PokerRoom getExisting(String roomId) {
    if (roomId == null || roomId.isBlank()) {
      return null;
    }
    return rooms.get(roomId.trim());
  }

  public void removeIfEmpty(String roomId) {
    PokerRoom room = rooms.get(roomId);
    if (room != null && room.isAbandoned()) {
      rooms.remove(roomId, room);
    }
  }

  GameDefinition pokerDefinition() {
    GameDefinition cached = pokerDefinition;
    if (cached != null) {
      return cached;
    }
    synchronized (this) {
      if (pokerDefinition == null) {
        Path path = ResourcePaths.resolveDataPrefixPath(POKER_NETWORK_PATH);
        if (!Files.isRegularFile(path)) {
          throw new IllegalStateException("Missing poker definition: " + path);
        }
        try {
          pokerDefinition = new GameDefinitionLoader().load(path);
        } catch (IOException e) {
          throw new IllegalStateException("Failed to load poker definition", e);
        }
      }
      return pokerDefinition;
    }
  }
}
