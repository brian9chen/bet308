package oogasalad.server.multiplayer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.util.ResourcePaths;
import org.junit.jupiter.api.Test;

class GameDefinitionParamOverridesTest {

  @Test
  void withParamDefaults_PokerNetworkDefinition_ReplacesBlindDefaults() throws IOException {
    Path path = ResourcePaths.resolveDataPrefixPath("data/games/network/poker_network.json");
    GameDefinition base = new GameDefinitionLoader().load(path);
    GameDefinition merged =
        GameDefinitionParamOverrides.withParamDefaults(
            base, Map.of("smallBlind", 25, "bigBlind", 50));
    assertEquals(25, merged.params().get("smallBlind").defaultValue());
    assertEquals(50, merged.params().get("bigBlind").defaultValue());
  }
}
