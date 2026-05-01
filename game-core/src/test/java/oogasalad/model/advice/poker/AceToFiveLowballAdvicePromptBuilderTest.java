package oogasalad.model.advice.poker;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.util.List;
import java.util.Map;
import oogasalad.model.advice.LLMAdviceEngine.AdvicePromptBuilder;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import org.junit.jupiter.api.Test;

class AceToFiveLowballAdvicePromptBuilderTest {

  @Test
  void buildSystemMessage_mentionsLowballRulesAndJsonFields() throws Exception {
    AdvicePromptBuilder builder = newBuilder();

    String sys = builder.buildSystemMessage();

    assertTrue(sys.contains("Ace-to-Five Lowball"));
    assertTrue(sys.contains("straights and flushes"));
    assertTrue(sys.contains("suggestedAction"));
    assertTrue(sys.contains("raiseAmount"));
  }

  @Test
  void buildPrompt_nullContext_throws() throws Exception {
    AdvicePromptBuilder builder = newBuilder();

    assertThrows(NullPointerException.class,
        () -> builder.buildPrompt(null, new HandActionLog(), List.of("fold")));
  }

  @Test
  void buildPrompt_includesLowballStateAndLegalActions() throws Exception {
    AdvicePromptBuilder builder = newBuilder();

    String prompt =
        builder.buildPrompt(new MinimalCtx(), new HandActionLog(), List.of("fold", "call"));

    assertTrue(prompt.contains("Ace of Hearts"));
    assertTrue(prompt.contains("best low"));
    assertTrue(prompt.contains("fold, call"));
    assertTrue(prompt.contains("valid JSON only"));
  }

  private static AdvicePromptBuilder newBuilder() throws Exception {
    Class<?> clazz = Class.forName("oogasalad.model.advice.poker.AceToFiveLowballAdvicePromptBuilder");
    Constructor<?> ctor = clazz.getDeclaredConstructor();
    return (AdvicePromptBuilder) ctor.newInstance();
  }

  private static final class MinimalCtx implements GameContext {
    @Override
    public String gameType() {
      return "ace_to_five_lowball";
    }

    @Override
    public String activePlayerId() {
      return "hero";
    }

    @Override
    public String currentPhase() {
      return "betting";
    }

    @Override
    public List<String> allPlayerIds() {
      return List.of("hero", "villain");
    }

    @Override
    public Map<String, Integer> playerBalances() {
      return Map.of("hero", 100, "villain", 100);
    }

    @Override
    public String toPromptFragment() {
      return "Hole cards: Ace of Hearts, 2 of Clubs, 4 of Diamonds, 6 of Spades, 8 of Hearts\nBest low hand wins.";
    }
  }
}
