package oogasalad.util;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Resolves bundled {@code data/} files regardless of JVM working directory (e.g. IntelliJ may use
 * the repo root while Maven uses {@code game-client/}).
 *
 * @author Andrew Li
 */
public final class ResourcePaths {

  private static final int MAX_PARENT_WALK_DEPTH = 12;

  private static volatile Path cachedDataRoot;

  private ResourcePaths() {
  }

  /**
   * Root directory that contains {@code games/}, {@code cards/}, etc.
   */
  public static Path dataRoot() {
    Path local = cachedDataRoot;
    if (local != null) {
      return local;
    }
    synchronized (ResourcePaths.class) {
      if (cachedDataRoot == null) {
        cachedDataRoot = computeDataRoot();
      }
      return cachedDataRoot;
    }
  }

  public static Path gamesRoot() {
    return dataRoot().resolve("games");
  }

  public static Path cardsRoot() {
    return dataRoot().resolve("cards");
  }

  /**
   * Resolves a path that uses the historical {@code data/...} layout. Absolute paths are returned
   * unchanged; other relative paths are resolved with {@link Path#of(String, String...)} against
   * the current working directory (for user files outside {@code data/}).
   */
  public static Path resolveDataPrefixPath(String pathWithOptionalDataPrefix) {
    Path asPath = Path.of(pathWithOptionalDataPrefix);
    if (asPath.isAbsolute()) {
      return asPath.normalize();
    }
    String norm = pathWithOptionalDataPrefix.replace('\\', '/');
    if (norm.startsWith("data/")) {
      return dataRoot().resolve(norm.substring("data/".length())).normalize();
    }
    return asPath;
  }

  /** Clears the cached data root (for tests in any module that depend on deterministic paths). */
  public static void clearCacheForTests() {
    cachedDataRoot = null;
  }

  /**
   * Forces bundled game data resolution (e.g. game server process that should read
   * {@code game-client/data} regardless of working directory).
   */
  public static void setDataRootOverride(Path dataRootDirectory) {
    cachedDataRoot = Objects.requireNonNull(dataRootDirectory, "dataRootDirectory").normalize();
  }

  private static Path computeDataRoot() {
    Path start = Path.of("").toAbsolutePath().normalize();
    Path found = scanForDataWithGames(start);
    if (found != null) {
      return found;
    }
    Path cur = start;
    for (int depth = 0; depth < MAX_PARENT_WALK_DEPTH && cur != null; depth++) {
      found = scanForDataWithGames(cur);
      if (found != null) {
        return found;
      }
      cur = cur.getParent();
    }
    return start.resolve("data");
  }

  private static Path scanForDataWithGames(Path base) {
    Path directGames = base.resolve("data").resolve("games");
    if (Files.isDirectory(directGames)) {
      return base.resolve("data");
    }
    Path nestedGames = base.resolve("game-client").resolve("data").resolve("games");
    if (Files.isDirectory(nestedGames)) {
      return base.resolve("game-client").resolve("data");
    }
    return null;
  }
}
