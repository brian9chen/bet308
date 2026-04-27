package oogasalad.model.advice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.llm.LLMClient;
import oogasalad.model.ai.llm.LLMClient.LLMException;
import org.junit.jupiter.api.Test;

/**
 * @author Carrie Hang
 */
class LLMAdviceEngineTest {

  private final GameContext ctx = new MinimalGameContext();
  private final HandActionLog log = new HandActionLog();

  @Test
  void advise_LlmJsonResponse_PopulatesActionDataAndConfidence() throws LLMException {
    LLMClient client = mock(LLMClient.class);
    LLMAdviceEngine.AdvicePromptBuilder promptBuilder = mock(LLMAdviceEngine.AdvicePromptBuilder.class);
    when(promptBuilder.buildSystemMessage()).thenReturn("SYS");
    when(promptBuilder.buildPrompt(any(), any(), any())).thenReturn("USR");
    when(client.complete(eq("SYS"), eq("USR"))).thenReturn(
        """
            {"suggestedAction":"raise","raiseAmount":220,"rationale":"Strong draw and fold equity.","confidence":"high"}
            """);

    LLMAdviceEngine engine = new LLMAdviceEngine(client, promptBuilder);
    LLMAdviceResult result = engine.advise(ctx, log, List.of("fold", "call", "raise"));

    assertEquals("raise", result.suggestedAction());
    assertEquals(220, result.actionData().get("raiseAmount"));
    assertEquals("high", result.confidence());
    verify(client).complete(eq("SYS"), eq("USR"));
  }

  @Test
  void advise_NonJsonResponse_UsesHeuristicCheckWithParseErrorRationale() throws LLMException {
    LLMClient client = mock(LLMClient.class);
    LLMAdviceEngine.AdvicePromptBuilder promptBuilder = mock(LLMAdviceEngine.AdvicePromptBuilder.class);
    when(promptBuilder.buildSystemMessage()).thenReturn(null);
    when(promptBuilder.buildPrompt(any(), any(), any())).thenReturn("USR");
    when(client.complete(eq("USR"))).thenReturn("not-json");

    LLMAdviceEngine engine = new LLMAdviceEngine(client, promptBuilder);
    LLMAdviceResult result = engine.advise(ctx, log, List.of("fold", "check"));

    assertEquals("check", result.suggestedAction());
    assertEquals("low", result.confidence());
    assertTrue(result.rationale().contains("Could not parse"));
  }

  @Test
  void advise_EmptyLegalActions_UnknownWithNoneConfidence() {
    LLMAdviceEngine engine = new LLMAdviceEngine(mock(LLMClient.class), mock(LLMAdviceEngine.AdvicePromptBuilder.class));
    LLMAdviceResult result = engine.advise(ctx, log, List.of());
    assertEquals("unknown", result.suggestedAction());
    assertEquals("none", result.confidence());
  }

  @Test
  void advise_LlmThrowsException_UnknownWithNoneConfidence() throws LLMException {
    LLMClient client = mock(LLMClient.class);
    LLMAdviceEngine.AdvicePromptBuilder promptBuilder = mock(LLMAdviceEngine.AdvicePromptBuilder.class);
    when(promptBuilder.buildSystemMessage()).thenReturn(null);
    when(promptBuilder.buildPrompt(any(), any(), any())).thenReturn("USR");
    when(client.complete(eq("USR"))).thenThrow(new LLMException("network"));

    LLMAdviceEngine engine = new LLMAdviceEngine(client, promptBuilder);
    LLMAdviceResult result = engine.advise(ctx, log, List.of("fold", "call"));

    assertEquals("unknown", result.suggestedAction());
    assertEquals("none", result.confidence());
  }

  private static final class MinimalGameContext implements GameContext {
    @Override
    public String gameType() {
      return "poker";
    }

    @Override
    public String activePlayerId() {
      return "You";
    }

    @Override
    public String currentPhase() {
      return "flop";
    }

    @Override
    public List<String> allPlayerIds() {
      return List.of("You", "bot1");
    }

    @Override
    public Map<String, Integer> playerBalances() {
      return Map.of("You", 1000, "bot1", 900);
    }

    @Override
    public String toPromptFragment() {
      return "game-state-fragment";
    }
  }
}
