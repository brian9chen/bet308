package oogasalad.model.engine.effects.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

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

class ExtraTurnHandlerTest {

  private static GameState emptyTable() {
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
  void describe_returnsStableIdAndTrigger() {
    ExtraTurnHandler h = new ExtraTurnHandler();
    CardEffectTypeDescriptor d = h.describe();
    assertEquals(ExtraTurnHandler.ID, d.id());
    assertTrue(d.supportedTriggers().contains(CardEffectTrigger.ON_PLAY));
  }

  @Test
  void apply_defaultVariable_setsTrue() {
    GameState state = emptyTable();
    CardEffectContext ctx =
        new CardEffectContext(
            CardEffectTrigger.ON_PLAY,
            null,
            "P1",
            null,
            null,
            Map.of(),
            state,
            mock(ExpressionEvaluator.class),
            null,
            null);
    new ExtraTurnHandler().apply(ctx);
    assertEquals(Boolean.TRUE, state.getVariable("extraTurn"));
  }

  @Test
  void apply_customVariableName() {
    GameState state = emptyTable();
    CardEffectContext ctx =
        new CardEffectContext(
            CardEffectTrigger.ON_PLAY,
            null,
            "P1",
            null,
            null,
            Map.of("variable", "myFlag"),
            state,
            mock(ExpressionEvaluator.class),
            null,
            null);
    new ExtraTurnHandler().apply(ctx);
    assertEquals(Boolean.TRUE, state.getVariable("myFlag"));
    assertNull(state.getVariable("extraTurn"));
  }
}
