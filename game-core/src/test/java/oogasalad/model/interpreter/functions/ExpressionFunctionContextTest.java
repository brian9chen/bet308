package oogasalad.model.interpreter.functions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.Test;

class ExpressionFunctionContextTest {

  @Test
  void constructor_nullStateOrEvaluator_throwsNullPointer() {
    GameState state = minimalState();
    ExpressionEvaluator eval = new ExpressionEvaluator(state);
    assertThrows(NullPointerException.class, () -> new ExpressionFunctionContext(null, eval));
    assertThrows(NullPointerException.class, () -> new ExpressionFunctionContext(state, null));
  }

  @Test
  void state_and_evaluator_exposeConstructorArgs() {
    GameState state = minimalState();
    ExpressionEvaluator eval = new ExpressionEvaluator(state);
    ExpressionFunctionContext ctx = new ExpressionFunctionContext(state, eval);
    assertSame(state, ctx.state());
    assertSame(eval, ctx.evaluator());
  }

  @Test
  void resolveZoneName_string_usesEvaluatorInterpolate() {
    GameState state = minimalState();
    ExpressionEvaluator eval = mock(ExpressionEvaluator.class);
    when(eval.interpolate("hand_$seat")).thenReturn("hand_P1");
    ExpressionFunctionContext ctx = new ExpressionFunctionContext(state, eval);
    assertEquals("hand_P1", ctx.resolveZoneName("hand_$seat"));
  }

  @Test
  void resolveZoneName_nonString_stringifies() {
    GameState state = minimalState();
    ExpressionEvaluator eval = new ExpressionEvaluator(state);
    ExpressionFunctionContext ctx = new ExpressionFunctionContext(state, eval);
    assertEquals("99", ctx.resolveZoneName(99));
  }

  @Test
  void asString_null_returnsEmpty() {
    ExpressionFunctionContext ctx =
        new ExpressionFunctionContext(minimalState(), new ExpressionEvaluator(minimalState()));
    assertEquals("", ctx.asString(null));
    assertEquals("x", ctx.asString("x"));
  }

  @Test
  void asDouble_numberOrString_orZero() {
    ExpressionFunctionContext ctx =
        new ExpressionFunctionContext(minimalState(), new ExpressionEvaluator(minimalState()));
    assertEquals(2.5, ctx.asDouble(2.5), 1e-9);
    assertEquals(7.0, ctx.asDouble("7"), 1e-9);
    assertEquals(0.0, ctx.asDouble("not-a-number"), 1e-9);
    assertEquals(0.0, ctx.asDouble(List.of()), 1e-9);
  }

  @Test
  void asInt_truncatesTowardZero() {
    ExpressionFunctionContext ctx =
        new ExpressionFunctionContext(minimalState(), new ExpressionEvaluator(minimalState()));
    assertEquals(3, ctx.asInt(3.9));
    assertEquals(-2, ctx.asInt(-2.1));
  }

  private static GameState minimalState() {
    Map<String, CardTemplate> cards =
        Map.of(
            "c1",
            new CardTemplate("c1", "One", "hearts", "1", "red", List.of(1), List.of(), null, null));
    Map<String, ZoneDefinition> zones =
        Map.of("hand", new ZoneDefinition("hand", null, Map.of(), "list", false));
    PlayerDefinition template = new PlayerDefinition(null, "Player", "human", 100);
    GameDefinition def =
        new GameDefinition(cards, Map.of(), zones, Map.of(), template, Map.of(), List.of(), Map.of());
    return new GameState(def, List.of("P1"), new Random(1));
  }
}
