package oogasalad.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import oogasalad.util.ResourcePaths;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Resolves paths to game definition JSON files and discovers available configurations under {@code
 * data/games}. Keeps file-system details out of UI classes.
 * 
 * @author Michael Setji
 */
public final class GameFileProvider {

  public static final Path GAMES_ROOT = ResourcePaths.gamesRoot();
  private static final Path DEFAULT_GAMES_DIRECTORY = GAMES_ROOT.resolve("default");

  private static final List<DefaultSlot> DEFAULT_SLOTS = List.of(
      new DefaultSlot("splash.tile.blackjack", "blackjack.json"),
      new DefaultSlot("splash.tile.poker", "poker_real_ai_4_handed.json"),
      new DefaultSlot("splash.tile.uno", "uno.json")
  );

  private record DefaultSlot(String resourceLabelKey, String fileName) {}

  /**
   * Built-in splash tiles: label resource keys and paths under {@link #DEFAULT_GAMES_DIRECTORY}.
   */
  public record PlayableDefault(String resourceLabelKey, Path definitionPath) {

    public String pathStringNormalized() {
      return definitionPath.toString().replace('\\', '/');
    }
  }

  /**
   * Returns the three default play options (paths may point at missing files until content is
   * packaged).
   */
  public List<PlayableDefault> getDefaultPlayableGames() {
    List<PlayableDefault> result = new ArrayList<>();
    for (DefaultSlot slot : DEFAULT_SLOTS) {
      result.add(new PlayableDefault(slot.resourceLabelKey, DEFAULT_GAMES_DIRECTORY.resolve(slot.fileName)));
    }
    return List.copyOf(result);
  }

  /**
   * All {@code .json} files under {@code rootDirectory}, as paths relative to {@code rootDirectory},
   * sorted lexicographically (forward slashes).
   */
  public static List<String> findAllAvailableGameConfigurations(Path rootDirectory) {
    if (!Files.isDirectory(rootDirectory)) {
      return List.of();
    }
    try (Stream<Path> walk = Files.walk(rootDirectory)) {
      return walk
          .filter(Files::isRegularFile)
          .filter(p -> p.getFileName().toString().endsWith(".json"))
          .map(rootDirectory::relativize)
          .map(p -> p.toString().replace('\\', '/'))
          .sorted(Comparator.naturalOrder())
          .toList();
    } catch (IOException e) {
      return List.of();
    }
  }

  public static Path resolveRelativeToGamesRoot(String relativePathUnderGames) {
    return GAMES_ROOT.resolve(relativePathUnderGames);
  }
}
