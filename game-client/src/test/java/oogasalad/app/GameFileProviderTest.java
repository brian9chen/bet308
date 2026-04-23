package oogasalad.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import oogasalad.util.GameFileProvider;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class GameFileProviderTest {

  @Test
  void getDefaultPlayableGames_returnsThreeEntriesInOrder() {
    GameFileProvider provider = new GameFileProvider();
    List<GameFileProvider.PlayableDefault> games = provider.getDefaultPlayableGames();
    assertEquals(3, games.size());
    assertEquals("splash.tile.blackjack", games.get(0).resourceLabelKey());
    assertEquals("splash.tile.poker", games.get(1).resourceLabelKey());
    assertEquals("splash.tile.uno", games.get(2).resourceLabelKey());
    assertTrue(
        games.get(0).pathStringNormalized().endsWith("data/games/default/blackjack.json")
            || games.get(0).pathStringNormalized().endsWith("data\\games\\default\\blackjack.json"));
  }

  @Test
  void findAllAvailableGameConfigurations_includesDefaultFolderJson() {
    List<String> paths =
        GameFileProvider.findAllAvailableGameConfigurations(GameFileProvider.GAMES_ROOT);
    assertTrue(
        paths.stream().anyMatch(p -> p.replace('\\', '/').equals("default/blackjack.json")),
        () -> "paths were: " + paths);
  }

  @Test
  void resolveRelativeToGamesRoot_joinsUnderDataGames() {
    Path full = GameFileProvider.resolveRelativeToGamesRoot("default/blackjack.json");
    assertTrue(full.toString().replace('\\', '/').endsWith("data/games/default/blackjack.json"));
  }
}
