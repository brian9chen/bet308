package oogasalad.model.advice.uno;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Set;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.uno.UnoGameContext;
import oogasalad.model.ai.uno.UnoGameContext.HandCard;
import oogasalad.model.ai.uno.UnoGameContext.PlayableCard;
import org.junit.jupiter.api.Test;

class UnoAdvicePromptBuilderTest {

  private final UnoAdvicePromptBuilder builder = new UnoAdvicePromptBuilder();

  private static UnoGameContext sampleContext() {
    return new UnoGameContext.Builder()
        .activePlayerId("You")
        .currentPhase("playRound")
        .allPlayerIds(List.of("You", "AI_1"))
        .currentColor("Red")
        .direction(1)
        .drawPileSize(10)
        .topDiscard("Red", "7", "Red 7")
        .hand(List.of(new HandCard("c1", "Red 5", "Red", "5")))
        .playableCards(
            List.of(
                new PlayableCard("c1", "5_red", "Red", "5"),
                new PlayableCard("c2", "wild_draw", "Wild", "WildDrawFour")))
        .opponentHandSizes(Map.of("AI_1", 3))
        .humanPlayerIds(Set.of("You"))
        .build();
  }

  @Test
  void buildSystemMessage_containsJsonShapeGuidance() {
    String sys = builder.buildSystemMessage();
    assertTrue(sys.contains("suggestedAction"));
    assertTrue(sys.contains("playCard"));
    assertTrue(sys.contains("chooseColor"));
    assertTrue(sys.contains("confidence"));
  }

  @Test
  void buildPrompt_nullContext_throws() {
    assertThrows(NullPointerException.class,
        () -> builder.buildPrompt(null, new HandActionLog(), List.of("drawCard")));
  }

  @Test
  void buildPrompt_nullLegalActions_throws() {
    assertThrows(NullPointerException.class,
        () -> builder.buildPrompt(sampleContext(), null, null));
  }

  @Test
  void buildPrompt_includesGameStateLegalActionsAndClosingInstruction() {
    String prompt =
        builder.buildPrompt(sampleContext(), new HandActionLog(), List.of("drawCard", "playCard"));
    assertTrue(prompt.contains("=== GAME STATE ==="));
    assertTrue(prompt.contains("UNO"));
    assertTrue(prompt.contains("=== YOUR LEGAL ACTIONS ==="));
    assertTrue(prompt.contains("drawCard, playCard"));
    assertTrue(prompt.contains("Provide the best recommendation now in valid JSON only."));
  }

  @Test
  void buildPrompt_withActionLog_appendsHistoryWithAmounts() {
    HandActionLog log = new HandActionLog();
    log.record("You", "drawCard", "playRound");
    log.record("AI_1", "bet", 20, "playRound");

    String prompt =
        builder.buildPrompt(sampleContext(), log, List.of("playCard"));

    assertTrue(prompt.contains("=== ROUND ACTION HISTORY ==="));
    assertTrue(prompt.contains("Human player drawCard"));
    assertTrue(prompt.contains("AI_1 bet 20"));
  }

  @Test
  void buildPrompt_playCardOnUnoContext_listsPlayableCardsAndWildDisplayUsesRank() {
    String prompt = builder.buildPrompt(sampleContext(), new HandActionLog(), List.of("playCard"));
    assertTrue(prompt.contains("=== PLAYABLE CARDS ==="));
    assertTrue(prompt.contains("Red 5 [c1]"));
    assertTrue(prompt.contains("WildDrawFour [c2]"));
  }

  @Test
  void buildPrompt_chooseColor_listsAvailableColors() {
    String prompt =
        builder.buildPrompt(sampleContext(), new HandActionLog(), List.of("chooseColor"));
    assertTrue(prompt.contains("=== AVAILABLE COLORS ==="));
    assertTrue(prompt.contains("Red, Yellow, Green, Blue"));
  }

  @Test
  void buildPrompt_playCardWithNonUnoContext_skipsPlayableSection() {
    GameContext plain = mock(GameContext.class);
    when(plain.gameType()).thenReturn("other");
    when(plain.activePlayerId()).thenReturn("p");
    when(plain.currentPhase()).thenReturn("");
    when(plain.allPlayerIds()).thenReturn(List.of());
    when(plain.playerBalances()).thenReturn(Map.of());
    when(plain.toPromptFragment()).thenReturn("OTHER_STATE");
    String prompt = builder.buildPrompt(plain, new HandActionLog(), List.of("playCard"));
    assertTrue(prompt.contains("OTHER_STATE"));
    assertFalse(prompt.contains("=== PLAYABLE CARDS ==="));
  }

  @Test
  void buildPrompt_actionWithoutAmount_omitsTrailingNumber() {
    HandActionLog log = new HandActionLog();
    log.record("You", "pass", "playRound");
    String prompt =
        builder.buildPrompt(sampleContext(), log, List.of("drawCard"));
    assertTrue(prompt.contains("Human player pass"));
    assertFalse(prompt.matches("(?s).*Human player pass \\d+.*"));
  }
}
