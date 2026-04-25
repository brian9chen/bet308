package oogasalad.model.sentence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.Phase;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.util.ResourcePaths;
import org.junit.jupiter.api.Test;

/**
 * Golden strings for the reference blackjack game's {@code setup} phase: loading JSON and formatting
 * steps must stay aligned with {@code action_schema.json} wording.
 */
class BlackjackSetupPhaseFormattingGoldenTest {

  private static final Path BLACKJACK =
      ResourcePaths.resolveDataPrefixPath("data/games/default/blackjack.json");

  @Test
  void formatStepList_BlackjackSetupPhase_MatchesGoldenLines() throws IOException {
    GameDefinition def = new GameDefinitionLoader().load(BLACKJACK);
    Phase setup = def.phases().get("setup");
    StepSentenceFormatter formatter = new StepSentenceFormatter();
    List<String> lines = formatter.formatStepList(setup.steps());

    assertEquals(
        List.of(
            "Build a deck by creating card instances and placing them in a zone. "
                + "deck definition id to build from standard52; "
                + "zone to place the built deck into drawPile.",
            "Randomly shuffle all cards in a zone. zone to shuffle drawPile."),
        lines);
  }
}
