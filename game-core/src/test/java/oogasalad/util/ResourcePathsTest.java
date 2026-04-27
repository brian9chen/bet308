package oogasalad.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ResourcePathsTest {

  @AfterEach
  void tearDown() {
    ResourcePaths.clearCacheForTests();
  }

  @Test
  void resolveDataPrefixPath_DefaultBlackjack_RegularFileOnClasspath() {
    ResourcePaths.clearCacheForTests();
    Path p = ResourcePaths.resolveDataPrefixPath("data/games/default/blackjack.json");
    assertTrue(Files.isRegularFile(p), () -> p.toAbsolutePath().toString());
  }

  @Test
  void resolveDataPrefixPath_absolutePath_normalizedUnchanged() {
    Path abs = Path.of("/tmp/abs-game.json").toAbsolutePath();
    assertEquals(abs.normalize(), ResourcePaths.resolveDataPrefixPath(abs.toString()));
  }

  @Test
  void resolveDataPrefixPath_relativeWithoutDataPrefix_usesWorkingDirectory() {
    Path p = ResourcePaths.resolveDataPrefixPath("relative/path.json");
    assertEquals(Path.of("relative/path.json"), p);
  }

  @Test
  void resolveDataPrefixPath_dataPrefix_stripsAndJoinsDataRoot() {
    ResourcePaths.clearCacheForTests();
    Path root = ResourcePaths.dataRoot();
    Path expected = root.resolve("games/default/blackjack.json").normalize();
    Path actual = ResourcePaths.resolveDataPrefixPath("data/games/default/blackjack.json");
    assertEquals(expected, actual);
  }

  @Test
  void gamesRoot_and_cardsRoot_areUnderDataRoot() {
    ResourcePaths.clearCacheForTests();
    Path data = ResourcePaths.dataRoot();
    assertEquals(data.resolve("games"), ResourcePaths.gamesRoot());
    assertEquals(data.resolve("cards"), ResourcePaths.cardsRoot());
  }

  @Test
  void dataRoot_isCached() {
    ResourcePaths.clearCacheForTests();
    Path a = ResourcePaths.dataRoot();
    Path b = ResourcePaths.dataRoot();
    assertEquals(a, b);
  }

  @Test
  void setDataRootOverride_forcesResolutionUnderGivenRoot() throws Exception {
    ResourcePaths.clearCacheForTests();
    Path tmp = Files.createTempDirectory("ooga-data-");
    try {
      Path games = Files.createDirectories(tmp.resolve("games"));
      Files.createFile(games.resolve("probe.json"));
      ResourcePaths.setDataRootOverride(tmp);
      assertEquals(tmp.resolve("games"), ResourcePaths.gamesRoot());
      assertTrue(Files.isRegularFile(ResourcePaths.gamesRoot().resolve("probe.json")));
    } finally {
      ResourcePaths.clearCacheForTests();
      deleteRecursively(tmp);
    }
  }

  @Test
  void setDataRootOverride_rejectsNull() {
    assertThrows(NullPointerException.class, () -> ResourcePaths.setDataRootOverride(null));
  }

  private static void deleteRecursively(Path root) {
    try {
      if (Files.isDirectory(root)) {
        try (var walk = Files.walk(root)) {
          walk.sorted((x, y) -> -x.compareTo(y)).forEach(p -> {
            try {
              Files.deleteIfExists(p);
            } catch (Exception ignored) {
            }
          });
        }
      } else {
        Files.deleteIfExists(root);
      }
    } catch (Exception ignored) {
    }
  }
}
