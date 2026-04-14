package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MacroStepLoaderTest {

  @Test
  void blackjackSetupMatchesBlackjackJsonSetupPhase() throws Exception {
    String raw = MacroStepLoader.readClasspathText("/macros/phases/blackjack_setup_drawpile.json");
    String json =
        MacroTemplateSubstitutor.substitute(
            raw, Map.of("deck", "standard52", "zone", "drawPile"));
    List<Step> steps = MacroStepLoader.loadStepsFromJson(json);
    assertEquals(2, steps.size());
    Step.Action build = assertInstanceOf(Step.Action.class, steps.get(0));
    Step.Action shuffle = assertInstanceOf(Step.Action.class, steps.get(1));
    assertEquals("buildDeck", build.action());
    assertEquals("standard52", build.params().get("deck"));
    assertEquals("drawPile", build.params().get("zone"));
    assertEquals("shuffle", shuffle.action());
    assertEquals("drawPile", shuffle.params().get("zone"));
  }
}
