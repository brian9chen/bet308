package oogasalad.net;

import java.io.IOException;
import java.nio.file.Path;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.util.ResourcePaths;

/**
 * Resolves multiplayer {@link GameDefinition} JSON paths for a server {@code gameType} via
 * {@link NetworkGameRegistry}.
 *
 * @author Brian Chen
 * @author Andrew Li
 */
public final class NetworkGameDefinitions {

  private NetworkGameDefinitions() {}

  /**
   * @param gameType case-insensitive id; must be registered in {@link NetworkGameRegistry}
   * @throws IOException if the resolved JSON file cannot be loaded
   * @throws IllegalArgumentException if {@code gameType} is not registered
   */
  public static GameDefinition load(String gameType) throws IOException {
    String rel = NetworkGameRegistry.pathFor(gameType)
        .orElseThrow(() -> new IllegalArgumentException("Unsupported gameType: " + gameType));
    Path path = ResourcePaths.resolveDataPrefixPath(rel);
    return new GameDefinitionLoader().load(path);
  }
}
