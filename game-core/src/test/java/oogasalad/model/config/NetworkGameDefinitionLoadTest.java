package oogasalad.model.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.util.ResourcePaths;
import org.junit.jupiter.api.Test;

/**
 * Ensures multiplayer-oriented game JSON under {@code data/games/network/} loads and validates.
 *
 * @author Brian Chen
 */
class NetworkGameDefinitionLoadTest {

  private static void assertLoadsAndValidates(Path path) throws IOException {
    GameDefinition def = new GameDefinitionLoader().load(path);
    List<String> issues = new GameValidator().validate(def);
    assertFalse(
        GameValidator.hasErrors(issues),
        path + ":\n" + String.join("\n", issues));
  }

  @Test
  void load_PokerNetworkJson_ValidatesWithTwoToEightPlayers() throws IOException {
    Path path =
        ResourcePaths.resolveDataPrefixPath("data/games/network/poker_network.json");
    assertLoadsAndValidates(path);
    GameDefinition def = new GameDefinitionLoader().load(path);
    assertEquals(2, def.meta().minPlayers());
    assertEquals(8, def.meta().maxPlayers());
  }

  @Test
  void load_UnoNetworkJson_ValidatesWithEmptyStaticSeats() throws IOException {
    Path path = ResourcePaths.resolveDataPrefixPath("data/games/network/uno_network.json");
    assertLoadsAndValidates(path);
    GameDefinition def = new GameDefinitionLoader().load(path);
    assertEquals(2, def.meta().minPlayers());
    assertEquals(8, def.meta().maxPlayers());
    assertTrue(def.players().isEmpty(), "network Uno should have no static AI seats");
  }
}
