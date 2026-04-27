package oogasalad.model.interpreter.turn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.Map;
import oogasalad.model.authoring.TurnStructure;
import oogasalad.model.interpreter.ActionExecutor;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.interpreter.TurnStructureExecutor;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TurnExecutionContextTest {

  @Mock private GameState state;
  @Mock private ExpressionEvaluator evaluator;
  @Mock private ActionExecutor actionExecutor;
  @Mock private TurnStructureExecutor turnExecutor;

  @Test
  void constructor_nullState_throws() {
    assertThrows(
        NullPointerException.class,
        () -> new TurnExecutionContext(null, evaluator, actionExecutor, turnExecutor));
  }

  @Test
  void constructor_nullEvaluator_throws() {
    assertThrows(
        NullPointerException.class,
        () -> new TurnExecutionContext(state, null, actionExecutor, turnExecutor));
  }

  @Test
  void constructor_nullActionExecutor_throws() {
    assertThrows(
        NullPointerException.class,
        () -> new TurnExecutionContext(state, evaluator, null, turnExecutor));
  }

  @Test
  void constructor_nullExecutor_throws() {
    assertThrows(
        NullPointerException.class,
        () -> new TurnExecutionContext(state, evaluator, actionExecutor, null));
  }

  @Test
  void accessors_exposeSameInstances() {
    TurnExecutionContext ctx =
        new TurnExecutionContext(state, evaluator, actionExecutor, turnExecutor);
    assertEquals(state, ctx.state());
    assertEquals(evaluator, ctx.evaluator());
    assertEquals(actionExecutor, ctx.actionExecutor());
  }

  @Test
  void executeTurnAction_delegatesToTurnExecutor() {
    TurnExecutionContext ctx =
        new TurnExecutionContext(state, evaluator, actionExecutor, turnExecutor);
    TurnStructure ts = minimalTurnStructure(Map.of());
    Map<String, Object> data = Map.of("c", 1);
    when(turnExecutor.executeTurnAction(ts, "act", "p1", data)).thenReturn(true);
    assertTrue(ctx.executeTurnAction(ts, "act", "p1", data));
    verify(turnExecutor).executeTurnAction(ts, "act", "p1", data);
  }

  @Test
  void executeDefaultAi_choosesFirstActionThatEndsTurn() {
    TurnExecutionContext ctx =
        new TurnExecutionContext(state, evaluator, actionExecutor, turnExecutor);
    var noEnd = new TurnStructure.TurnAction(null, null, null, false, false, false);
    var ends = new TurnStructure.TurnAction(null, null, null, false, false, true);
    Map<String, TurnStructure.TurnAction> actions = new LinkedHashMap<>();
    actions.put("a", noEnd);
    actions.put("pickMe", ends);
    actions.put("b", noEnd);
    TurnStructure ts = minimalTurnStructure(actions);
    when(turnExecutor.executeTurnAction(eq(ts), eq("pickMe"), eq("z"), eq(Map.of())))
        .thenReturn(true);
    assertEquals("pickMe", ctx.executeDefaultAi(ts, "z"));
    verify(turnExecutor).executeTurnAction(ts, "pickMe", "z", Map.of());
  }

  @Test
  void executeDefaultAi_noEndingAction_returnsEmpty() {
    TurnExecutionContext ctx =
        new TurnExecutionContext(state, evaluator, actionExecutor, turnExecutor);
    var noEnd = new TurnStructure.TurnAction(null, null, null, false, false, false);
    TurnStructure ts = minimalTurnStructure(Map.of("x", noEnd));
    assertEquals("", ctx.executeDefaultAi(ts, "p"));
  }

  @Test
  void executeDefaultAi_notNull() {
    var ctx =
        new TurnExecutionContext(
            mock(GameState.class),
            mock(ExpressionEvaluator.class),
            mock(ActionExecutor.class),
            mock(TurnStructureExecutor.class));
    assertNotNull(ctx);
  }

  private static TurnStructure minimalTurnStructure(
      Map<String, TurnStructure.TurnAction> turnActions) {
    return new TurnStructure("none", null, null, null, turnActions, null, null, null);
  }
}
