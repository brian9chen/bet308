package oogasalad.model.engine.effects.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.PoolDefinition;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.engine.effects.CardEffectContext;
import oogasalad.model.engine.effects.CardEffectTrigger;
import oogasalad.model.engine.effects.CardEffectTypeDescriptor;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.Test;

class SetVarHandlerTest {

  private static GameState table() {
    GameDefinition def =
        new GameDefinition(
            Map.of(),
            Map.of(),
            Map.of("z", new ZoneDefinition("z", null, Map.of(), "stack", false)),
            Map.of(),
            new PlayerDefinition(null, "Player", "human", 0),
            Map.of(),
            List.of(),
            Map.of(),
            Map.of(),
            null,
            null,
            Map.of(),
            null,
            Map.of("pot", new PoolDefinition("pot", 0)));
    return new GameState(def, List.of("P1"), new Random(1));
  }

  @Test
  void describe_listsSupportedTriggers() {
    CardEffectTypeDescriptor d = new SetVarHandler().describe();
    assertEquals(SetVarHandler.ID, d.id());
    assertTrue(d.supportedTriggers().contains(CardEffectTrigger.ON_PLAY));
  }

  @Test
  void apply_stringValue_passesThroughInterpolate() {
    GameState state = table();
    ExpressionEvaluator ev = mock(ExpressionEvaluator.class);
    when(ev.interpolate("hello $x")).thenReturn("hello world");
    CardEffectContext ctx =
        new CardEffectContext(
            CardEffectTrigger.ON_PLAY,
            null,
            "P1",
            null,
            null,
            Map.of("variable", "msg", "value", "hello $x"),
            state,
            ev,
            null,
            null);
    new SetVarHandler().apply(ctx);
    verify(ev).interpolate("hello $x");
    assertEquals("hello world", state.getVariable("msg"));
  }

  @Test
  void apply_numericValue_noInterpolate() {
    GameState state = table();
    ExpressionEvaluator ev = mock(ExpressionEvaluator.class);
    CardEffectContext ctx =
        new CardEffectContext(
            CardEffectTrigger.ON_PLAY,
            null,
            "P1",
            null,
            null,
            Map.of("variable", "n", "value", 42),
            state,
            ev,
            null,
            null);
    new SetVarHandler().apply(ctx);
    assertEquals(42, state.getVariable("n"));
  }

  @Test
  void apply_blankVariable_noOp() {
    GameState state = table();
    ExpressionEvaluator ev = mock(ExpressionEvaluator.class);
    CardEffectContext ctx =
        new CardEffectContext(
            CardEffectTrigger.ON_PLAY,
            null,
            "P1",
            null,
            null,
            Map.of("variable", "  ", "value", 1),
            state,
            ev,
            null,
            null);
    new SetVarHandler().apply(ctx);
    assertNull(state.getVariable("n"));
  }
}
