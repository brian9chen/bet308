package oogasalad.util;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ResourcePathsTest {

  @Test
  void resolveDataPrefixPath_DefaultBlackjack_RegularFileOnClasspath() {
    ResourcePaths.clearCacheForTests();
    Path p = ResourcePaths.resolveDataPrefixPath("data/games/default/blackjack.json");
    assertTrue(Files.isRegularFile(p), () -> p.toAbsolutePath().toString());
  }
}
