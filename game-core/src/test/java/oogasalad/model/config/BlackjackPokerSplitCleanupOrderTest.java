package oogasalad.model.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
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
    assertFalse(
        clearAllZonesIndex >= 0 && clearAllZonesIndex < humanPromptIndex,
        "Bug: clearAllZones runs before replay prompt, so players cannot view final board");
    assertTrue(
        hasClearInPlayAgainBranch(steps),
        "Expected clearAllZones to run only when replaying the next hand");
  }

  @Test
  void allGameDefinitions_standardCleanupKeepsBoardVisibleUntilReplay() throws IOException {
    Path gamesDir = ResourcePaths.resolveDataPrefixPath("data/games");
    GameDefinitionLoader loader = new GameDefinitionLoader();

    try (Stream<Path> paths = Files.walk(gamesDir)) {
      for (Path gamePath : paths.filter(p -> p.toString().endsWith(".json")).toList()) {
        GameDefinition def = loader.load(gamePath);
        Procedure cleanup = def.procedures().get("standardCleanup");
        if (cleanup == null) {
          continue;
        }
        List<Step> steps = cleanup.steps();
        int promptIndex = findHumanReplayPromptIndex(steps);
        int clearIndex = findActionIndex(steps, "clearAllZones");
        if (promptIndex < 0 || clearIndex < 0) {
          continue;
        }
        assertFalse(
            clearIndex < promptIndex,
            "clearAllZones appears before replay prompt in " + gamesDir.relativize(gamePath));
      }
    }
  }

  @Test
  void builtinStandardCleanup_shouldPromptBeforeClearingZones() throws IOException {
    Path builtinsPath = Path.of("src/main/resources/procedures/builtins.json");
    String builtinsJson = Files.readString(builtinsPath, StandardCharsets.UTF_8);
    JsonObject root = JsonParser.parseString(builtinsJson).getAsJsonObject();
    JsonObject standardCleanup = root.getAsJsonObject("standardCleanup");
    assertNotNull(standardCleanup, "Expected standardCleanup in builtins");

    JsonArray steps = standardCleanup.getAsJsonArray("steps");
    int promptIndex = -1;
    int clearIndex = -1;
    for (int i = 0; i < steps.size(); i++) {
      JsonObject step = steps.get(i).getAsJsonObject();
      String type = step.get("type").getAsString();
      if ("action".equals(type) && "clearAllZones".equals(step.get("action").getAsString())) {
        clearIndex = i;
      }
      if ("forEach".equals(type) && step.has("where")
          && "player.type == 'human'".equals(step.get("where").getAsString())) {
        promptIndex = i;
      }
    }

    assertTrue(promptIndex >= 0, "Expected human replay prompt in built-in standardCleanup");
    assertFalse(
        clearIndex >= 0 && clearIndex < promptIndex,
        "Built-in clearAllZones should not run before replay prompt");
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

  private boolean hasClearInPlayAgainBranch(List<Step> steps) {
    for (Step step : steps) {
      if (!(step instanceof Step.If ifStep)) {
        continue;
      }
      if (!"endChoice == 'playAgain'".equals(ifStep.condition())) {
        continue;
      }
      for (Step thenStep : ifStep.thenSteps()) {
        if (thenStep instanceof Step.Action action && "clearAllZones".equals(action.action())) {
          return true;
        }
      }
    }
    return false;
  }
}
