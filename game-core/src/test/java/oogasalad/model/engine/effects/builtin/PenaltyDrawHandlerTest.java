package oogasalad.model.engine.effects.builtin;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Map;
import oogasalad.model.engine.effects.CardEffectContext;
import oogasalad.model.engine.effects.CardEffectTrigger;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.Test;

class PenaltyDrawHandlerTest {

  private static CardEffectContext context(GameState state, Map<String, Object> params) {
    return new CardEffectContext(
        CardEffectTrigger.ON_PLAY, null, "actor", null, null, params,
        state, mock(ExpressionEvaluator.class), null, null);
  }

  @Test
  void apply_NullDrawPenalty_SetsToAmount() {
    GameState state = mock(GameState.class);
    when(state.getVariable("drawPenalty")).thenReturn(null);

    new PenaltyDrawHandler().apply(context(state, Map.of("amount", 2)));

    verify(state).setVariable("drawPenalty", 2);
  }

  @Test
  void apply_ExistingDrawPenalty_AddsAmount() {
    GameState state = mock(GameState.class);
    when(state.getVariable("drawPenalty")).thenReturn(2);

    new PenaltyDrawHandler().apply(context(state, Map.of("amount", 4)));

    verify(state).setVariable("drawPenalty", 6);
  }

  @Test
  void apply_CustomVariableName_UpdatesThatKey() {
    GameState state = mock(GameState.class);
    when(state.getVariable("customPenalty")).thenReturn(1);

    new PenaltyDrawHandler().apply(
        context(state, Map.of("amount", 3, "variable", "customPenalty")));

    verify(state).setVariable("customPenalty", 4);
  }

  @Test
  void apply_NonPositiveAmount_DoesNotTouchState() {
    GameState state = mock(GameState.class);

    new PenaltyDrawHandler().apply(context(state, Map.of("amount", 0)));
    new PenaltyDrawHandler().apply(context(state, Map.of("amount", -5)));

    verifyNoInteractions(state);
  }
}
