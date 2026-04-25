package oogasalad.model.config;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.util.ResourcePaths;
import org.junit.jupiter.api.Test;

class TexasHoldemStreetRefactorTest {

  private static void assertGameJsonValidates(Path path) throws IOException {
    GameDefinition def = new GameDefinitionLoader().load(path);
    List<String> issues = new GameValidator().validate(def);
    assertFalse(
        GameValidator.hasErrors(issues),
        path + ":\n" + String.join("\n", issues));
  }

  /** Loads bundled heads-up Hold'em JSON (includes {@code runStreet} in procedures). */
  @Test
  void gameDefinitionLoader_HeadsUpPokerPath_ValidatesWithoutErrors() throws IOException {
    assertGameJsonValidates(
        ResourcePaths.resolveDataPrefixPath("data/games/poker_real_ai_heads_up.json"));
  }
}
