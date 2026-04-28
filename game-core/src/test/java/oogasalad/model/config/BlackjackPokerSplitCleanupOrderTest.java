package oogasalad.model.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.Procedure;
import oogasalad.model.authoring.Step;
import oogasalad.util.ResourcePaths;
import org.junit.jupiter.api.Test;

/**
 * Regression test: end-of-hand board should remain visible until replay choice is made.
 */
class BlackjackPokerSplitCleanupOrderTest {

  private static final Path HYBRID_GAME =
      ResourcePaths.resolveDataPrefixPath("data/games/blackjack_poker_split.json");

  @Test
  void standardCleanup_shouldPromptBeforeClearingZones() throws IOException {
    GameDefinition def = new GameDefinitionLoader().load(HYBRID_GAME);
    Procedure cleanup = def.procedures().get("standardCleanup");
    assertNotNull(cleanup, "Expected standardCleanup procedure");

    List<Step> steps = cleanup.steps();
    int clearAllZonesIndex = findActionIndex(steps, "clearAllZones");
    int humanPromptIndex = findHumanReplayPromptIndex(steps);

    assertTrue(humanPromptIndex >= 0, "Expected a human playAgain/exit prompt in standardCleanup");
    assertTrue(clearAllZonesIndex >= 0, "Expected clearAllZones in standardCleanup");
    assertFalse(
        clearAllZonesIndex < humanPromptIndex,
        "Bug: clearAllZones runs before replay prompt, so players cannot view final board");
  }

  private int findActionIndex(List<Step> steps, String actionName) {
    for (int i = 0; i < steps.size(); i++) {
      Step step = steps.get(i);
      if (step instanceof Step.Action action && actionName.equals(action.action())) {
        return i;
      }
    }
    return -1;
  }

  private int findHumanReplayPromptIndex(List<Step> steps) {
    for (int i = 0; i < steps.size(); i++) {
      Step step = steps.get(i);
      if (!(step instanceof Step.ForEach forEach)) {
        continue;
      }
      if (!"players".equals(forEach.target()) || !"player".equals(forEach.variable())) {
        continue;
      }
      if (!"player.type == 'human'".equals(forEach.where())) {
        continue;
      }
      for (Step inner : forEach.steps()) {
        if (inner instanceof Step.Action action && "askAction".equals(action.action())) {
          Object actionsObj = action.params().get("actions");
          if (actionsObj instanceof List<?> actions
              && actions.contains("playAgain")
              && actions.contains("exit")) {
            return i;
          }
        }
      }
    }
    return -1;
  }
}
