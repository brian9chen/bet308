package oogasalad.model.engine.effects.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.Step;
import oogasalad.model.engine.effects.CardEffectContext;
import oogasalad.model.engine.effects.CardEffectTrigger;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.Test;

class ChooseColorHandlerTest {

  @Test
  void apply_ActorIdPresent_EnqueuesAskColorActionForPlayer() {
    List<Step> enqueued = new ArrayList<>();
    CardEffectContext ctx = new CardEffectContext(
        CardEffectTrigger.ON_PLAY, null, "alice", null, null, Map.of(),
        mock(GameState.class), mock(ExpressionEvaluator.class), null, enqueued::add);

    new ChooseColorHandler().apply(ctx);

    assertEquals(1, enqueued.size());
    Step.Action action = assertInstanceOf(Step.Action.class, enqueued.getFirst());
    assertEquals("askAction", action.action());
    assertEquals("alice", action.params().get("player"));
    assertEquals(List.of("chooseColor"), action.params().get("actions"));

    @SuppressWarnings("unchecked")
    Map<String, Object> inputs = (Map<String, Object>) action.params().get("actionInputs");
    assertTrue(inputs.containsKey("chooseColor"));
  }

  @Test
  void apply_NullActivePlayerId_NoStepsEnqueued() {
    List<Step> enqueued = new ArrayList<>();
    CardEffectContext ctx = new CardEffectContext(
        CardEffectTrigger.ON_PLAY, null, null, null, null, Map.of(),
        mock(GameState.class), mock(ExpressionEvaluator.class), null, enqueued::add);

    new ChooseColorHandler().apply(ctx);

    assertTrue(enqueued.isEmpty());
  }

  @Test
  void apply_VariableParamOverride_InputBindingUsesCustomName() {
    List<Step> enqueued = new ArrayList<>();
    CardEffectContext ctx = new CardEffectContext(
        CardEffectTrigger.ON_PLAY, null, "alice", null, null,
        Map.of("variable", "myColor"),
        mock(GameState.class), mock(ExpressionEvaluator.class), null, enqueued::add);

    new ChooseColorHandler().apply(ctx);

    Step.Action action = (Step.Action) enqueued.getFirst();
    @SuppressWarnings("unchecked")
    Map<String, Object> inputs = (Map<String, Object>) action.params().get("actionInputs");
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> chooseInputs = (List<Map<String, Object>>) inputs.get("chooseColor");
    assertEquals("myColor", chooseInputs.getFirst().get("name"));
  }
}
