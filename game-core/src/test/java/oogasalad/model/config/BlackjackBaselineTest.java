package oogasalad.model.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.Phase;
import oogasalad.model.authoring.Step;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.util.ResourcePaths;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Phase 0 baseline: reference blackjack JSON loads, validates, round-trips through the writer, and
 * starts the authored engine without error.
 */
class BlackjackBaselineTest {

  private static final Path BLACKJACK =
      ResourcePaths.resolveDataPrefixPath("data/games/default/blackjack.json");

  @Test
  void defaultBlackjackDataJson_FileExistsAtResolvedPath() {
    assertTrue(Files.exists(BLACKJACK), "Expected " + BLACKJACK.toAbsolutePath());
  }

  @Test
  void gameValidator_LoadedDefaultBlackjack_NoErrorSeverityIssues() throws IOException {
    GameDefinition def = new GameDefinitionLoader().load(BLACKJACK);
    List<String> issues = new GameValidator().validate(def);
    assertFalse(GameValidator.hasErrors(issues), () -> String.join("\n", issues));
  }

  @Test
  void gameDefinitionWriter_BlackjackRoundTrip_SamePhasesAndStepCounts(@TempDir Path tempDir) throws IOException {
    GameDefinitionLoader loader = new GameDefinitionLoader();
    GameDefinition original = loader.load(BLACKJACK);
    Path out = tempDir.resolve("blackjack-roundtrip.json");
    new GameDefinitionWriter().write(original, out);
    GameDefinition roundtrip = loader.load(out);

    assertEquals(original.phaseOrder(), roundtrip.phaseOrder());
    assertEquals(original.phases().keySet(), roundtrip.phases().keySet());
    for (String phaseName : original.phases().keySet()) {
      Phase p0 = original.phases().get(phaseName);
      Phase p1 = roundtrip.phases().get(phaseName);
      assertEquals(
          countStepsDeep(p0.steps()),
          countStepsDeep(p1.steps()),
          "step tree size mismatch in phase " + phaseName);
    }
  }

  @Test
  void authoredGameEngine_BlackjackDefinition_StartYieldsNonNullState() throws IOException {
    GameDefinition def = new GameDefinitionLoader().load(BLACKJACK);
    AuthoredGameEngine engine =
        new AuthoredGameEngine(def, List.of("TestPlayer"), new Random(1));
    engine.start();
    assertNotNull(engine.gameState());
  }

  private static int countStepsDeep(List<Step> steps) {
    if (steps == null) {
      return 0;
    }
    int n = 0;
    for (Step s : steps) {
      n +=
          1
              + switch (s) {
                case Step.ForEach f -> countStepsDeep(f.steps());
                case Step.If i ->
                    countStepsDeep(i.thenSteps()) + countStepsDeep(i.elseSteps());
                case Step.While w -> countStepsDeep(w.steps());
                case Step.Action _, Step.Call _ -> 0;
              };
    }
    return n;
  }
}
