package oogasalad.server.multiplayer;

import java.util.Map;
import java.util.Objects;

/**
 * Immutable host configuration for a multiplayer room, created via {@code POST /rooms} and consumed
 * when players connect over WebSocket.
 *
 * @param roomId unique id returned to the client
 * @param gameType {@code poker} or {@code uno}
 * @param maxPlayers table capacity (2–8)
 * @param params optional rule overrides (e.g. blinds); may be empty
 * @author Brian Chen
 */
public record RoomConfig(
    String roomId, String gameType, int maxPlayers, Map<String, Object> params) {

  public RoomConfig {
    Objects.requireNonNull(roomId, "roomId");
    Objects.requireNonNull(gameType, "gameType");
    roomId = roomId.trim();
    gameType = gameType.trim().toLowerCase();
    params = params == null ? Map.of() : Map.copyOf(params);
    if (roomId.isEmpty()) {
      throw new IllegalArgumentException("roomId");
    }
  }
}
