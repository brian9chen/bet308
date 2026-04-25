package oogasalad.model.engine.effects.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.Map;
import oogasalad.model.engine.effects.CardEffectContext;
import oogasalad.model.engine.effects.CardEffectTrigger;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.Test;

class SkipNextHandlerTest {

  private static CardEffectContext context(GameState state, Map<String, Object> params) {
    return new CardEffectContext(
        CardEffectTrigger.ON_PLAY, null, "actor", null, null, params,
        state, mock(ExpressionEvaluator.class), null, null);
  }

  @Test
  void apply_EmptyParams_SetsDefaultSkipNextTrue() {
    GameState state = mock(GameState.class);
    new SkipNextHandler().apply(context(state, Map.of()));
    verify(state).setVariable("skipNext", true);
  }

  @Test
  void apply_VariableParam_UsesCustomFlagName() {
    GameState state = mock(GameState.class);
    new SkipNextHandler().apply(context(state, Map.of("variable", "myFlag")));
    verify(state).setVariable("myFlag", true);
  }

  @Test
  void describe_SkipNextHandler_IdAndOnPlaySupport() {
    SkipNextHandler h = new SkipNextHandler();
    assertEquals("skipNext", h.describe().id());
    assertEquals(true, h.describe().supports(CardEffectTrigger.ON_PLAY));
  }
}
