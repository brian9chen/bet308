package oogasalad.net;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Single source of truth for the {@code gameType} → network game-definition path mapping
 * shared by the server (when materializing a {@code GameRoom}) and the client (when bootstrapping
 * a {@code RemoteGameplaySession}). Replaces the {@code "uno".equals(gt) ? UNO : POKER} branches
 * that used to live in both modules.
 *
 * <p>Adding a new networked game type means adding one entry here; both client and server pick it
 * up automatically.
 *
 * @author Allen Yao
 * @author Andrew Li
 */
public final class NetworkGameRegistry {

  private static final Map<String, String> PATHS;

  static {
    Map<String, String> entries = new LinkedHashMap<>();
    entries.put("poker", "data/games/network/poker_network.json");
    entries.put("uno", "data/games/network/uno_network.json");
    PATHS = Collections.unmodifiableMap(entries);
  }

  private NetworkGameRegistry() {}

  /**
   * @param gameType server-side game type identifier (case-insensitive)
   * @return resource-relative path of the network JSON, or empty when the game type is unknown
   */
  public static Optional<String> pathFor(String gameType) {
    if (gameType == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(PATHS.get(gameType.trim().toLowerCase(Locale.ROOT)));
  }

  /** @return immutable set of game types that have a registered network definition */
  public static Set<String> supportedGameTypes() {
    return PATHS.keySet();
  }

  /** @return whether {@code gameType} (case-insensitive) is registered */
  public static boolean isSupported(String gameType) {
    return pathFor(gameType).isPresent();
  }
}
