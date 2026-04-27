package oogasalad.model.ai.uno;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.uno.UnoGameContext.HandCard;
import oogasalad.model.ai.uno.UnoGameContext.PlayableCard;
import org.junit.jupiter.api.Test;

/**
 * @author Brian Chen
 */
class UnoFallbackEngineTest {

  private final UnoFallbackEngine engine = new UnoFallbackEngine();

  @Test
  void decideAction_SkipOverNumberInPlayable_PrefersActionCard() {
    UnoGameContext ctx = unoContext(
        List.of(
            new HandCard("c1", "Red 5", "Red", "5"),
            new HandCard("c2", "Red Skip", "Red", "Skip")),
        List.of(
            new PlayableCard("c1", "5_of_red", "Red", "5"),
            new PlayableCard("c2", "skip_of_red", "Red", "Skip")));

    AIDecisionResult r = engine.decideAction(ctx, new HandActionLog(), List.of("playCard", "drawCard"));
    assertEquals("playCard", r.action());
    assertEquals("c2", r.actionData().get("cardId"));
  }

  @Test
  void decideAction_WildAndNumberInPlayable_PrefersNumberOverWild() {
    UnoGameContext ctx = unoContext(
        List.of(
            new HandCard("c1", "Wild", "Wild", "Wild"),
            new HandCard("c2", "Red 3", "Red", "3")),
        List.of(
            new PlayableCard("c1", "wild_of_wild", "Wild", "Wild"),
            new PlayableCard("c2", "3_of_red", "Red", "3")));

    AIDecisionResult r = engine.decideAction(ctx, new HandActionLog(), List.of("playCard", "drawCard"));
    assertEquals("playCard", r.action());
    assertEquals("c2", r.actionData().get("cardId"));
  }

  @Test
  void decideAction_EmptyPlayableList_ReturnsDrawCard() {
    UnoGameContext ctx = unoContext(
        List.of(new HandCard("c1", "Blue 8", "Blue", "8")),
        List.of());

    AIDecisionResult r = engine.decideAction(ctx, new HandActionLog(), List.of("playCard", "drawCard"));
    assertEquals("drawCard", r.action());
  }

  @Test
  void decideAction_ChooseColorOnly_PicksModeNonWildColor() {
    UnoGameContext ctx = unoContext(
        List.of(
            new HandCard("c1", "Red 1", "Red", "1"),
            new HandCard("c2", "Red 2", "Red", "2"),
            new HandCard("c3", "Blue 3", "Blue", "3"),
            new HandCard("c4", "Wild", "Wild", "Wild")),
        List.of());

    AIDecisionResult r = engine.decideAction(ctx, new HandActionLog(), List.of("chooseColor"));
    assertEquals("chooseColor", r.action());
    assertEquals("Red", r.actionData().get("chosenColor"));
  }

  @Test
  void decideAction_ChooseColorOnlyExcludingWild_UsesLoneNonWildColor() {
    UnoGameContext ctx = unoContext(
        List.of(
            new HandCard("c1", "Wild", "Wild", "Wild"),
            new HandCard("c2", "Green 5", "Green", "5")),
        List.of());

    AIDecisionResult r = engine.decideAction(ctx, new HandActionLog(), List.of("chooseColor"));
    assertEquals("chooseColor", r.action());
    assertEquals("Green", r.actionData().get("chosenColor"));
  }

  @Test
  void decideAction_EmptyLegalActions_ThrowsIllegalArgument() {
    UnoGameContext ctx = unoContext(List.of(), List.of());
    assertThrows(IllegalArgumentException.class,
        () -> engine.decideAction(ctx, new HandActionLog(), List.of()));
  }

  @Test
  void decideAction_NullContext_ThrowsNullPointer() {
    assertThrows(NullPointerException.class,
        () -> engine.decideAction(null, new HandActionLog(), List.of("drawCard")));
  }

  @Test
  void decideAction_nullLegalActions_ThrowsNullPointer() {
    UnoGameContext ctx = unoContext(List.of(), List.of());
    assertThrows(NullPointerException.class,
        () -> engine.decideAction(ctx, new HandActionLog(), null));
  }

  @Test
  void chooseColorOnNonUnoContext_returnsFirstLegal() {
    GameContext plain = new GameContext() {
      @Override
      public String gameType() {
        return "other";
      }

      @Override
      public String activePlayerId() {
        return "a";
      }

      @Override
      public String currentPhase() {
        return "p";
      }

      @Override
      public List<String> allPlayerIds() {
        return List.of();
      }

      @Override
      public Map<String, Integer> playerBalances() {
        return Map.of();
      }

      @Override
      public String toPromptFragment() {
        return "x";
      }
    };
    AIDecisionResult r = engine.decideAction(plain, new HandActionLog(), List.of("chooseColor", "x"));
    assertEquals("chooseColor", r.action());
  }

  @Test
  void drawTwoOutranksPlainNumber() {
    UnoGameContext ctx = unoContext(
        List.of(
            new HandCard("c1", "Red 4", "Red", "4"),
            new HandCard("c2", "Red Draw Two", "Red", "DrawTwo")),
        List.of(
            new PlayableCard("c1", "4r", "Red", "4"),
            new PlayableCard("c2", "d2r", "Red", "DrawTwo")));
    AIDecisionResult r = engine.decideAction(ctx, new HandActionLog(), List.of("playCard", "drawCard"));
    assertEquals("c2", r.actionData().get("cardId"));
  }

  @Test
  void decideAction_OnlySoleArbitraryAction_ReturnsThatAction() {
    UnoGameContext ctx = unoContext(List.of(), List.of());
    AIDecisionResult r = engine.decideAction(ctx, new HandActionLog(), List.of("someOther"));
    assertEquals("someOther", r.action());
  }

  @Test
  void decideAction_chooseColorWithOnlyWildCards_defaultsToRed() {
    UnoGameContext ctx =
        unoContext(
            List.of(
                new HandCard("c1", "Wild", "Wild", "Wild"),
                new HandCard("c2", "Wild Draw Four", "Wild", "WildDrawFour")),
            List.of());
    AIDecisionResult r =
        engine.decideAction(ctx, new HandActionLog(), List.of("chooseColor"));
    assertEquals("Red", r.actionData().get("chosenColor"));
  }

  @Test
  void decideAction_reverseRankTreatedAsActionCardOverNumber() {
    UnoGameContext ctx =
        unoContext(
            List.of(
                new HandCard("c1", "Red 9", "Red", "9"),
                new HandCard("c2", "Yellow Reverse", "Yellow", "Reverse")),
            List.of(
                new PlayableCard("c1", "9_red", "Red", "9"),
                new PlayableCard("c2", "rev_yellow", "Yellow", "Reverse")));
    AIDecisionResult r =
        engine.decideAction(ctx, new HandActionLog(), List.of("playCard", "drawCard"));
    assertEquals("playCard", r.action());
    assertEquals("c2", r.actionData().get("cardId"));
  }

  @Test
  void decideAction_OnlyWildInPlayable_PlaysWild() {
    UnoGameContext ctx = unoContext(
        List.of(
            new HandCard("c1", "Wild", "Wild", "Wild"),
            new HandCard("c2", "Blue 8", "Blue", "8")),
        List.of(
            new PlayableCard("c1", "wild_of_wild", "Wild", "Wild")));

    AIDecisionResult r = engine.decideAction(ctx, new HandActionLog(), List.of("playCard", "drawCard"));
    assertEquals("playCard", r.action());
    assertEquals("c1", r.actionData().get("cardId"));
  }

  private static UnoGameContext unoContext(List<HandCard> hand, List<PlayableCard> playable) {
    return new UnoGameContext.Builder()
        .activePlayerId("AI_1")
        .currentPhase("playRound")
        .allPlayerIds(List.of("AI_1", "You"))
        .currentColor("Red")
        .direction(1)
        .drawPileSize(50)
        .topDiscard("Red", "5", "Red 5")
        .hand(hand)
        .playableCards(playable)
        .opponentHandSizes(Map.of("You", 5))
        .humanPlayerIds(Set.of("You"))
        .build();
  }
}
