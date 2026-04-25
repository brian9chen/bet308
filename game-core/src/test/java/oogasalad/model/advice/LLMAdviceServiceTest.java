package oogasalad.model.advice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.Test;

/**
 * @author Carrie Hang
 */
class LLMAdviceServiceTest {

  @Test
  void getAdvice_GameStatePath_FactoryContextThenAdvise() {
    LLMAdviceEngine engine = mock(LLMAdviceEngine.class);
    GameContext context = mock(GameContext.class);
    GameState gameState = mock(GameState.class);
    HandActionLog log = new HandActionLog();
    List<String> legalActions = List.of("fold", "call");
    LLMAdviceResult expected =
        new LLMAdviceResult("call", Map.of(), "Pot odds justify calling.", null, null);

    LLMAdviceService.GameContextFactory factory = (gs, pid) -> context;
    LLMAdviceService service = new LLMAdviceService(engine, factory);
    when(engine.advise(eq(context), eq(log), eq(legalActions))).thenReturn(expected);

    LLMAdviceResult result = service.getAdvice(gameState, "You", log, legalActions);

    assertEquals("call", result.suggestedAction());
    verify(engine).advise(eq(context), eq(log), eq(legalActions));
  }

  @Test
  void getAdvice_PrebuiltContext_PassesThroughToAdvise() {
    LLMAdviceEngine engine = mock(LLMAdviceEngine.class);
    LLMAdviceService service = new LLMAdviceService(engine, (gs, pid) -> mock(GameContext.class));
    GameContext context = mock(GameContext.class);
    HandActionLog log = new HandActionLog();
    List<String> legalActions = List.of("check", "bet");

    when(engine.advise(any(), any(), any())).thenReturn(
        new LLMAdviceResult("check", Map.of(), "Free card available.", "medium", null));

    LLMAdviceResult result = service.getAdvice(context, log, legalActions);

    assertEquals("check", result.suggestedAction());
    assertEquals("medium", result.confidence());
  }
}
