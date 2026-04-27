package oogasalad.model.ai.uno;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Set;
import oogasalad.model.ai.GameContext;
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
  void buildPrompt_nullContextOrNullLegalList_throws() {
    assertThrows(NullPointerException.class,
        () -> builder.buildPrompt(null, new HandActionLog(), List.of("drawCard")));
    assertThrows(NullPointerException.class,
        () -> builder.buildPrompt(testContext(), new HandActionLog(), null));
  }

  @Test
  void buildPrompt_playableWildCard_usesRankOnlyInPlayableBlock() {
    UnoGameContext ctx =
        new UnoGameContext.Builder()
            .activePlayerId("AI_1")
            .currentPhase("playRound")
            .allPlayerIds(List.of("AI_1", "You"))
            .currentColor("Red")
            .direction(1)
            .drawPileSize(0)
            .topDiscard("Red", "2", "Red 2")
            .hand(
                List.of(
                    new HandCard("c1", "Wild Draw Four", "Wild", "WildDrawFour")))
            .playableCards(
                List.of(new PlayableCard("c1", "wdf", "Wild", "WildDrawFour")))
            .opponentHandSizes(Map.of("You", 3))
            .humanPlayerIds(Set.of("You"))
            .build();
    String prompt = builder.buildPrompt(ctx, new HandActionLog(), List.of("playCard", "drawCard"));
    assertTrue(prompt.contains("=== PLAYABLE CARDS ==="));
    assertTrue(prompt.contains("WildDrawFour [c1]"));
  }

  @Test
  void buildSystemMessage_NonNullText_ReferencesUnoAndLegalActionNames() {
    String sys = builder.buildSystemMessage();
    assertNotNull(sys);
    assertTrue(sys.contains("UNO"));
    assertTrue(sys.contains("playCard"));
    assertTrue(sys.contains("drawCard"));
    assertTrue(sys.contains("chooseColor"));
  }

  @Test
  void buildPrompt_ContextWithPlayableCards_IncludesStatePlayablesAndActions() {
    UnoGameContext ctx = testContext();
    String prompt = builder.buildPrompt(ctx, new HandActionLog(), List.of("playCard", "drawCard"));

    assertTrue(prompt.contains("GAME STATE"));
    assertTrue(prompt.contains("Red"));
    assertTrue(prompt.contains("PLAYABLE CARDS"));
    assertTrue(prompt.contains("card_0"));
    assertTrue(prompt.contains("LEGAL ACTIONS"));
  }

  @Test
  void buildPrompt_ChooseColorOnly_ListsAvailableColors() {
    UnoGameContext ctx = testContext();
    String prompt = builder.buildPrompt(ctx, null, List.of("chooseColor"));

    assertTrue(prompt.contains("AVAILABLE COLORS"));
    assertTrue(prompt.contains("Red, Yellow, Green, Blue"));
  }

  @Test
  void buildPrompt_NonEmptyHandLog_IncludesActionHistory() {
    UnoGameContext ctx = testContext();
    HandActionLog log = new HandActionLog();
    log.record("You", "playCard", "playRound");
    log.record("AI_1", "drawCard", "playRound");

    String prompt = builder.buildPrompt(ctx, log, List.of("playCard", "drawCard"));
    assertTrue(prompt.contains("ROUND ACTION HISTORY"));
    assertTrue(prompt.contains("Human player"));
  }

  @Test
  void parseResponse_LineWithPlayCardId_ReturnsActionWithCardId() {
    AIDecisionResult r = builder.parseResponse("playCard card_42", List.of("playCard", "drawCard"));
    assertNotNull(r);
    assertEquals("playCard", r.action());
    assertEquals("card_42", r.actionData().get("cardId"));
  }

  @Test
  void parseResponse_DrawWord_ReturnsDrawCard() {
    AIDecisionResult r = builder.parseResponse("drawCard", List.of("playCard", "drawCard"));
    assertNotNull(r);
    assertEquals("drawCard", r.action());
  }

  @Test
  void parseResponse_ChooseColorLine_ReturnsDataWithColor() {
    AIDecisionResult r = builder.parseResponse("chooseColor Green", List.of("chooseColor"));
    assertNotNull(r);
    assertEquals("chooseColor", r.action());
    assertEquals("Green", r.actionData().get("chosenColor"));
  }

  @Test
  void parseResponse_ChooseColorLowercase_NormalizesToCanonicalCase() {
    AIDecisionResult r = builder.parseResponse("chooseColor red", List.of("chooseColor"));
    assertNotNull(r);
    assertEquals("Red", r.actionData().get("chosenColor"));
  }

  @Test
  void parseResponse_GarbageWithDrawAndPlay_DefaultsToDraw() {
    AIDecisionResult r = builder.parseResponse("???", List.of("playCard", "drawCard"));
    assertNotNull(r);
    assertEquals("drawCard", r.action());
  }

  @Test
  void parseResponse_OnlyChooseColorLegal_DefaultsToFirstWhenUnparseable() {
    AIDecisionResult r = builder.parseResponse("???", List.of("chooseColor"));
    assertNotNull(r);
    assertEquals("chooseColor", r.action());
  }

  @Test
  void buildPrompt_nonUnoContextWithPlayCard_skipsPlayableSection() {
    GameContext plain = mock(GameContext.class);
    when(plain.gameType()).thenReturn("other");
    when(plain.activePlayerId()).thenReturn("p");
    when(plain.currentPhase()).thenReturn("");
    when(plain.allPlayerIds()).thenReturn(List.of());
    when(plain.playerBalances()).thenReturn(Map.of());
    when(plain.toPromptFragment()).thenReturn("OTHER");
    String prompt =
        builder.buildPrompt(plain, new HandActionLog(), List.of("playCard", "drawCard"));
    assertTrue(prompt.contains("OTHER"));
    assertTrue(prompt.contains("LEGAL ACTIONS"));
    assertTrue(prompt.contains("playCard, drawCard"));
    assertTrue(prompt.contains("What is your action?"));
    assertTrue(prompt.contains("if playCard, include the card ID"));
    assertFalse(prompt.contains("=== PLAYABLE CARDS ==="));
  }

  @Test
  void buildPrompt_actionLogWithAmount_appendsChipAmount() {
    UnoGameContext ctx = testContext();
    HandActionLog log = new HandActionLog();
    log.record("You", "bet", 15, "playRound");
    String prompt = builder.buildPrompt(ctx, log, List.of("drawCard"));
    assertTrue(prompt.contains("Human player bet 15"));
  }

  @Test
  void parseResponse_playCardLowercasePrefix_extractsId() {
    AIDecisionResult r =
        builder.parseResponse("playcard card_x", List.of("playCard", "drawCard"));
    assertEquals("playCard", r.action());
    assertEquals("card_x", r.actionData().get("cardId"));
  }

  @Test
  void parseResponse_substringMatchesFold_returnsFold() {
    AIDecisionResult r =
        builder.parseResponse("I think we should fold here", List.of("fold", "call"));
    assertEquals("fold", r.action());
  }

  @Test
  void parseResponse_unparseableText_prefersDrawCardWhenPresent() {
    AIDecisionResult r =
        builder.parseResponse("no recognizable tokens", List.of("chooseColor", "drawCard"));
    assertEquals("drawCard", r.action());
  }

  @Test
  void parseResponse_chooseColorWithInvalidColor_stillMatchesChooseColorKeyword() {
    AIDecisionResult r =
        builder.parseResponse("chooseColor purple", List.of("chooseColor", "drawCard"));
    assertEquals("chooseColor", r.action());
    assertFalse(r.actionData().containsKey("chosenColor"));
  }

  @Test
  void parseResponse_NullOrBlankString_DefaultsToDraw() {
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
