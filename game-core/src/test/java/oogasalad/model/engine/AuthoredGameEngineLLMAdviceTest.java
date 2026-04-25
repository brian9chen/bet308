package oogasalad.model.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;
import java.util.Random;
import oogasalad.model.advice.LLMAdviceResult;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.util.ResourcePaths;
import org.junit.jupiter.api.Test;

/**
 * @author Carrie Hang
 */
class AuthoredGameEngineLLMAdviceTest {

  @Test
  void requestLLMAdvice_NotInAwaitingInputState_ReturnsUnknownUnavailableRationale() throws IOException {
    GameDefinition definition =
        new GameDefinitionLoader()
            .load(ResourcePaths.resolveDataPrefixPath("data/games/poker_real_ai_heads_up.json"));
    AuthoredGameEngine engine = new AuthoredGameEngine(definition, List.of("You"), new Random(7));

    LLMAdviceResult result = engine.requestLLMAdvice("You", List.of("fold", "call", "raise"));

    assertEquals("unknown", result.suggestedAction());
    assertEquals("none", result.confidence());
    assertTrue(result.rationale().toLowerCase().contains("unavailable")
        || result.rationale().toLowerCase().contains("waiting"));
  }
}
