package oogasalad.model.interpreter.turn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.AiStrategy;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.TurnStructure;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.interpreter.ActionExecutor;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.interpreter.TurnStructureExecutor;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.ZoneState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Exercises built-in win-condition and AI strategy handlers registered in the standard registries.
 */
@ExtendWith(MockitoExtension.class)
class TurnBuiltinHandlersTest {

  @Test
  void emptyHand_whenHandHasCards_doesNotSetGameOver() {
    TurnWinConditionHandler h =
        TurnWinConditionRegistry.withBuiltins().find("emptyHand").orElseThrow();
    GameState state = mock(GameState.class);
    ZoneState hand = mock(ZoneState.class);
    when(state.zone("hand_1")).thenReturn(hand);
    when(hand.isEmpty()).thenReturn(false);
    TurnExecutionContext ctx = context(state);

    h.check(
        ctx,
        new TurnStructure.WinCondition("emptyHand", Map.of()),
        "p1",
        "hand_1");

    verify(state, never()).setVariable(eq("gameOver"), any());
  }

  @Test
  void emptyHand_whenHandIsEmpty_setsWinner() {
    TurnWinConditionHandler h =
        TurnWinConditionRegistry.withBuiltins().find("emptyHand").orElseThrow();
    GameState state = mock(GameState.class);
    ZoneState hand = mock(ZoneState.class);
    when(state.zone("h")).thenReturn(hand);
    when(hand.isEmpty()).thenReturn(true);
    TurnExecutionContext ctx = context(state);

    h.check(
        ctx,
        new TurnStructure.WinCondition("emptyHand", Map.of()),
        "winner",
        "h");

    verify(state).setVariable("gameOver", true);
    verify(state).setVariable("winnerPlayer", "winner");
  }

  @Test
  void thresholdHit_whenBelowThreshold_hits() {
    TurnAiStrategyHandler h =
        TurnAiStrategyRegistry.withBuiltins().find("thresholdHit").orElseThrow();
    GameState state = mock(GameState.class);
    ExpressionEvaluator ev = mock(ExpressionEvaluator.class);
    when(ev.computeHandTotal("hand_dealer")).thenReturn(10);
    when(state.getParam("dealerStandThreshold")).thenReturn(17);
    TurnStructureExecutor ex = mock(TurnStructureExecutor.class);
    var hit = new TurnStructure.TurnAction(null, null, null, false, false, false);
    var stand = new TurnStructure.TurnAction(null, null, null, false, false, true);
    TurnStructure ts =
        new TurnStructure(
            "none", null, null, null, Map.of("hit", hit, "stand", stand), null, null, null);
    TurnExecutionContext ctx = new TurnExecutionContext(state, ev, mock(ActionExecutor.class), ex);
    AiStrategy ai =
        new AiStrategy("thresholdHit", Map.of("standAt", "$params.dealerStandThreshold"));

    String choice = h.execute(ctx, ts, ai, "dealer");
    assertEquals("hit", choice);
    verify(ex).executeTurnAction(ts, "hit", "dealer", Map.of());
  }

  @Test
  void thresholdHit_whenAtOrAboveThreshold_stands() {
    TurnAiStrategyHandler h =
        TurnAiStrategyRegistry.withBuiltins().find("thresholdHit").orElseThrow();
    GameState state = mock(GameState.class);
    ExpressionEvaluator ev = mock(ExpressionEvaluator.class);
    when(ev.computeHandTotal("hand_p1")).thenReturn(20);
    when(state.getParam("dealerStandThreshold")).thenReturn(17);
    TurnStructureExecutor ex = mock(TurnStructureExecutor.class);
    var hit = new TurnStructure.TurnAction(null, null, null, false, false, false);
    var stand = new TurnStructure.TurnAction(null, null, null, false, false, true);
    TurnStructure ts =
        new TurnStructure(
            "none", null, null, null, Map.of("hit", hit, "stand", stand), null, null, null);
    TurnExecutionContext ctx = new TurnExecutionContext(state, ev, mock(ActionExecutor.class), ex);
    AiStrategy ai =
        new AiStrategy("thresholdHit", Map.of("standAt", "$params.dealerStandThreshold"));

    String choice = h.execute(ctx, ts, ai, "p1");
    assertEquals("stand", choice);
    verify(ex).executeTurnAction(ts, "stand", "p1", Map.of());
  }

  @Test
  void handScoreThreshold_whenBelowFold_folds() {
    TurnAiStrategyHandler h =
        TurnAiStrategyRegistry.withBuiltins().find("handScoreThreshold").orElseThrow();
    GameState state = mock(GameState.class);
    ExpressionEvaluator ev = mock(ExpressionEvaluator.class);
    when(ev.evaluateNumber("pokerHand('hand_p1')")).thenReturn(5.0);
    TurnStructureExecutor ex = mock(TurnStructureExecutor.class);
    var fold = new TurnStructure.TurnAction(null, null, null, false, false, true);
    var call = new TurnStructure.TurnAction(null, null, null, false, false, true);
    TurnStructure ts =
        new TurnStructure(
            "none", null, null, null, Map.of("fold", fold, "call", call), null, null, null);
    TurnExecutionContext ctx = new TurnExecutionContext(state, ev, mock(ActionExecutor.class), ex);
    AiStrategy ai = new AiStrategy("handScoreThreshold", Map.of("foldBelow", 100));

    String choice = h.execute(ctx, ts, ai, "p1");
    assertEquals("fold", choice);
    verify(ex).executeTurnAction(ts, "fold", "p1", Map.of());
  }

  @Test
  void handScoreThreshold_whenAtOrAbove_calls() {
    TurnAiStrategyHandler h =
        TurnAiStrategyRegistry.withBuiltins().find("handScoreThreshold").orElseThrow();
    GameState state = mock(GameState.class);
    ExpressionEvaluator ev = mock(ExpressionEvaluator.class);
    when(ev.evaluateNumber("pokerHand('hand_p1')")).thenReturn(500.0);
    TurnStructureExecutor ex = mock(TurnStructureExecutor.class);
    var fold = new TurnStructure.TurnAction(null, null, null, false, false, true);
    var call = new TurnStructure.TurnAction(null, null, null, false, false, true);
    TurnStructure ts =
        new TurnStructure(
            "none", null, null, null, Map.of("fold", fold, "call", call), null, null, null);
    TurnExecutionContext ctx = new TurnExecutionContext(state, ev, mock(ActionExecutor.class), ex);
    AiStrategy ai = new AiStrategy("handScoreThreshold", Map.of("foldBelow", 100));

    String choice = h.execute(ctx, ts, ai, "p1");
    assertEquals("call", choice);
    verify(ex).executeTurnAction(ts, "call", "p1", Map.of());
  }

  @Test
  void priorityMatch_emptyHand_drawsWhenPlayUnavailable() {
    TurnAiStrategyHandler h =
        TurnAiStrategyRegistry.withBuiltins().find("priorityMatch").orElseThrow();
    GameState state = mock(GameState.class);
    ExpressionEvaluator ev = mock(ExpressionEvaluator.class);
    ZoneState hand = mock(ZoneState.class);
    when(hand.cards()).thenReturn(List.of());
    when(state.zone("hand_p1")).thenReturn(hand);
    ZoneState discard = mock(ZoneState.class);
    when(discard.isEmpty()).thenReturn(true);
    when(state.zone("discardPile")).thenReturn(discard);
    TurnStructureExecutor ex = mock(TurnStructureExecutor.class);
    var draw = new TurnStructure.TurnAction(null, null, null, false, false, false);
    TurnStructure ts =
        new TurnStructure(
            "none", null, null, null, Map.of("drawCard", draw), null, null, null);
    TurnExecutionContext ctx = new TurnExecutionContext(state, ev, mock(ActionExecutor.class), ex);
    AiStrategy ai = new AiStrategy("priorityMatch", Map.of("discardPile", "discardPile"));

    String choice = h.execute(ctx, ts, ai, "p1");
    assertEquals("drawCard", choice);
    verify(ex).executeTurnAction(ts, "drawCard", "p1", Map.of());
  }

  @Test
  void priorityMatch_playsWhenHandMatchesCurrentColor() {
    TurnAiStrategyHandler h =
        TurnAiStrategyRegistry.withBuiltins().find("priorityMatch").orElseThrow();
    GameState state = mock(GameState.class);
    ExpressionEvaluator ev = mock(ExpressionEvaluator.class);
    CardInstance inHand = new CardInstance("inst1", "c_hand", true);
    ZoneState hand = mock(ZoneState.class);
    when(hand.cards()).thenReturn(List.of(inHand));
    when(state.zone("hand_p1")).thenReturn(hand);
    ZoneState discard = mock(ZoneState.class);
    when(discard.isEmpty()).thenReturn(false);
    when(discard.peekTop()).thenReturn(new CardInstance("top1", "c_top", true));
    when(state.zone("pile")).thenReturn(discard);
    when(state.getCardTemplate("c_hand"))
        .thenReturn(
            new CardTemplate(
                "c_hand", "H7", "Hearts", "7", "red", List.of(7), List.of(), "", ""));
    when(state.getCardTemplate("c_top"))
        .thenReturn(
            new CardTemplate(
                "c_top", "C2", "Clubs", "2", "black", List.of(2), List.of(), "", ""));
    when(state.getVariable("currentColor")).thenReturn("Hearts");
    TurnStructureExecutor ex = mock(TurnStructureExecutor.class);
    var play = new TurnStructure.TurnAction(null, null, null, false, false, false);
    TurnStructure ts =
        new TurnStructure(
            "none", null, null, null, Map.of("playCard", play), null, null, null);
    TurnExecutionContext ctx = new TurnExecutionContext(state, ev, mock(ActionExecutor.class), ex);
    AiStrategy ai = new AiStrategy("priorityMatch", Map.of("discardPile", "pile"));

    String choice = h.execute(ctx, ts, ai, "p1");
    assertEquals("playCard", choice);
    verify(ex)
        .executeTurnAction(
            eq(ts),
            eq("playCard"),
            eq("p1"),
            argThat(m -> "inst1".equals(m.get("cardId"))));
  }

  private static TurnExecutionContext context(GameState state) {
    return new TurnExecutionContext(
        state,
        mock(ExpressionEvaluator.class),
        mock(ActionExecutor.class),
        mock(TurnStructureExecutor.class));
  }
}
