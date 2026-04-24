package oogasalad.net;

import java.io.IOException;
import java.nio.file.Path;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.util.ResourcePaths;

/**
 * Resolves multiplayer {@link GameDefinition} JSON paths for a server {@code gameType}.
 *
 * @author Brian Chen
 */
public final class NetworkGameDefinitions {

  private static final String POKER_NETWORK = "data/games/network/poker_network.json";
  private static final String UNO_NETWORK = "data/games/network/uno_network.json";

  private NetworkGameDefinitions() {}

  /**
   * @param gameType {@code poker} or {@code uno} (case-insensitive)
   */
  public static GameDefinition load(String gameType) throws IOException {
    String gt = gameType == null ? "" : gameType.trim().toLowerCase();
    String rel = "uno".equals(gt) ? UNO_NETWORK : POKER_NETWORK;
    Path path = ResourcePaths.resolveDataPrefixPath(rel);
    return new GameDefinitionLoader().load(path);
  }
}
