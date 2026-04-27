package oogasalad.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import oogasalad.util.GameFileProvider;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class GameFileProviderTest {

  @Test
  void getDefaultPlayableGames_ThreeDefaults_OrderedLabelKeys() {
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
  void findAllAvailableGameConfigurations_GamesRoot_IncludesDefaultBlackjack() {
    List<String> paths =
        GameFileProvider.findAllAvailableGameConfigurations(GameFileProvider.GAMES_ROOT);
    assertTrue(
        paths.stream().anyMatch(p -> p.replace('\\', '/').equals("default/blackjack.json")),
        () -> "paths were: " + paths);
  }

  @Test
  void resolveRelativeToGamesRoot_DefaultPath_EndsWithDataGamesJson() {
    Path full = GameFileProvider.resolveRelativeToGamesRoot("default/blackjack.json");
    assertTrue(full.toString().replace('\\', '/').endsWith("data/games/default/blackjack.json"));
  }

  @Test
  void isDefaultGamesRelativePath_DefaultJsonTrue_CustomFalse() {
    assertTrue(GameFileProvider.isDefaultGamesRelativePath("default/blackjack.json"));
    assertFalse(GameFileProvider.isDefaultGamesRelativePath("custom/foo.json"));
  }

  @Test
  void dataGamePickerLabel_StandardPaths_ReadableLabels() {
    assertEquals("blackjack.json", GameFileProvider.dataGamePickerLabel("default/blackjack.json"));
    assertEquals("poker_network.json", GameFileProvider.dataGamePickerLabel("network/poker_network.json"));
    assertEquals(
        "variants/texas.json",
        GameFileProvider.dataGamePickerLabel("variants/texas.json"));
  }

  @Test
  void isNetworkGamesRelativePath_NetworkTrue_DefaultFalse() {
    assertTrue(GameFileProvider.isNetworkGamesRelativePath("network/uno_network.json"));
    assertFalse(GameFileProvider.isNetworkGamesRelativePath("default/blackjack.json"));
  }
}
