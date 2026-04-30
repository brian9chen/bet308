package oogasalad.model.ai.poker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.util.List;
import java.util.Map;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.llm.PromptBuilder;
import org.junit.jupiter.api.Test;

class AceToFiveLowballPromptBuilderTest {

  @Test
  void buildSystemMessage_text_referencesAceToFiveLowballRules() throws Exception {
    PromptBuilder builder = newBuilder();

    String sys = builder.buildSystemMessage();

    assertNotNull(sys);
    assertTrue(sys.contains("Ace-to-Five Lowball"));
    assertTrue(sys.contains("straights and flushes"));
    assertTrue(sys.contains("best low hand"));
  }

  @Test
  void buildPrompt_nullContextOrNullActions_throwsNullPointer() throws Exception {
    PromptBuilder builder = newBuilder();
    HandActionLog log = new HandActionLog();

    assertThrows(NullPointerException.class, () -> builder.buildPrompt(null, log, List.of("call")));
    assertThrows(NullPointerException.class,
        () -> builder.buildPrompt(new MinimalCtx(), log, null));
  }

  @Test
  void buildPrompt_contextAndActions_includesLowballStateAndActionList() throws Exception {
    PromptBuilder builder = newBuilder();

    String prompt = builder.buildPrompt(new MinimalCtx(), new HandActionLog(), List.of("fold", "call"));

    assertTrue(prompt.contains("=== GAME STATE ==="));
    assertTrue(prompt.contains("Ace of Hearts"));
    assertTrue(prompt.contains("fold, call"));
    assertTrue(prompt.contains("best low"));
  }

  @Test
  void parseResponse_raiseWithAmount_returnsRaiseData() throws Exception {
    PromptBuilder builder = newBuilder();

    AIDecisionResult result = builder.parseResponse("raise 120", List.of("fold", "raise"));

    assertEquals("raise", result.action());
    assertEquals(120, result.actionData().get("raiseAmount"));
  }

  @Test
  void parseResponse_unmatchedText_returnsNull() throws Exception {
    PromptBuilder builder = newBuilder();

    assertNull(builder.parseResponse("something else", List.of("fold", "call")));
  }

  private static PromptBuilder newBuilder() throws Exception {
    Class<?> clazz = Class.forName("oogasalad.model.ai.poker.AceToFiveLowballPromptBuilder");
    Constructor<?> ctor = clazz.getDeclaredConstructor();
    return (PromptBuilder) ctor.newInstance();
  }

  private static final class MinimalCtx implements GameContext {
    @Override
    public String gameType() {
      return "ace_to_five_lowball";
    }

    @Override
    public String activePlayerId() {
      return "bot1";
    }

    @Override
    public String currentPhase() {
      return "betting";
    }

    @Override
    public List<String> allPlayerIds() {
      return List.of("You", "bot1");
    }

    @Override
    public Map<String, Integer> playerBalances() {
      return Map.of("You", 900, "bot1", 800);
    }

    @Override
    public String toPromptFragment() {
      return "Hole cards: Ace of Hearts, 2 of Clubs, 4 of Diamonds, 6 of Spades, 8 of Hearts\nBest low hand wins.";
    }
  }
}
