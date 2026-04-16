package oogasalad.model.ai.uno;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.uno.UnoGameContext.HandCard;
import oogasalad.model.ai.uno.UnoGameContext.PlayableCard;
import org.junit.jupiter.api.Test;

/**
 * @author Brian Chen
 */
class UnoPromptBuilderTest {

  private final UnoPromptBuilder builder = new UnoPromptBuilder();

  @Test
  void buildSystemMessage_containsUnoInstructions() {
    String sys = builder.buildSystemMessage();
    assertNotNull(sys);
    assertTrue(sys.contains("UNO"));
    assertTrue(sys.contains("playCard"));
    assertTrue(sys.contains("drawCard"));
    assertTrue(sys.contains("chooseColor"));
  }

  @Test
  void buildPrompt_includesGameStateAndPlayableCards() {
    UnoGameContext ctx = testContext();
    String prompt = builder.buildPrompt(ctx, new HandActionLog(), List.of("playCard", "drawCard"));

    assertTrue(prompt.contains("GAME STATE"));
    assertTrue(prompt.contains("Red"));
    assertTrue(prompt.contains("PLAYABLE CARDS"));
    assertTrue(prompt.contains("card_0"));
    assertTrue(prompt.contains("LEGAL ACTIONS"));
  }

  @Test
  void buildPrompt_includesColorChoicesWhenRelevant() {
    UnoGameContext ctx = testContext();
    String prompt = builder.buildPrompt(ctx, null, List.of("chooseColor"));

    assertTrue(prompt.contains("AVAILABLE COLORS"));
    assertTrue(prompt.contains("Red, Yellow, Green, Blue"));
  }

  @Test
  void buildPrompt_includesActionHistory() {
    UnoGameContext ctx = testContext();
    HandActionLog log = new HandActionLog();
    log.record("You", "playCard", "playRound");
    log.record("AI_1", "drawCard", "playRound");

    String prompt = builder.buildPrompt(ctx, log, List.of("playCard", "drawCard"));
    assertTrue(prompt.contains("ROUND ACTION HISTORY"));
    assertTrue(prompt.contains("Human player"));
  }

  @Test
  void parseResponse_extractsPlayCardWithId() {
    AIDecisionResult r = builder.parseResponse("playCard card_42", List.of("playCard", "drawCard"));
    assertNotNull(r);
    assertEquals("playCard", r.action());
    assertEquals("card_42", r.actionData().get("cardId"));
  }

  @Test
  void parseResponse_extractsDrawCard() {
    AIDecisionResult r = builder.parseResponse("drawCard", List.of("playCard", "drawCard"));
    assertNotNull(r);
    assertEquals("drawCard", r.action());
  }

  @Test
  void parseResponse_extractsChooseColor() {
    AIDecisionResult r = builder.parseResponse("chooseColor Green", List.of("chooseColor"));
    assertNotNull(r);
    assertEquals("chooseColor", r.action());
    assertEquals("Green", r.actionData().get("chosenColor"));
  }

  @Test
  void parseResponse_normalizesColorCase() {
    AIDecisionResult r = builder.parseResponse("chooseColor red", List.of("chooseColor"));
    assertNotNull(r);
    assertEquals("Red", r.actionData().get("chosenColor"));
  }

  @Test
  void parseResponse_fallsBackToDrawForGarbage() {
    AIDecisionResult r = builder.parseResponse("???", List.of("playCard", "drawCard"));
    assertNotNull(r);
    assertEquals("drawCard", r.action());
  }

  @Test
  void parseResponse_returnsFirstLegalWhenNoDrawCard() {
    AIDecisionResult r = builder.parseResponse("???", List.of("chooseColor"));
    assertNotNull(r);
    assertEquals("chooseColor", r.action());
  }

  @Test
  void parseResponse_handlesNullAndBlank() {
    AIDecisionResult r1 = builder.parseResponse(null, List.of("drawCard"));
    assertEquals("drawCard", r1.action());

    AIDecisionResult r2 = builder.parseResponse("   ", List.of("drawCard"));
    assertEquals("drawCard", r2.action());
  }

  private static UnoGameContext testContext() {
    return new UnoGameContext.Builder()
        .activePlayerId("AI_1")
        .currentPhase("playRound")
        .allPlayerIds(List.of("AI_1", "You"))
        .currentColor("Red")
        .direction(1)
        .drawPileSize(50)
        .topDiscard("Red", "5", "Red 5")
        .hand(List.of(
            new HandCard("card_0", "Red 3", "Red", "3"),
            new HandCard("card_1", "Blue 8", "Blue", "8")))
        .playableCards(List.of(
            new PlayableCard("card_0", "3_of_red", "Red", "3")))
        .opponentHandSizes(Map.of("You", 4))
        .humanPlayerIds(Set.of("You"))
        .build();
  }
}
