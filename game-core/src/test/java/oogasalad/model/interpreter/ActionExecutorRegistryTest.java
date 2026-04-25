package oogasalad.model.interpreter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.Step;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.engine.effects.CardEffectEngine;
import oogasalad.model.engine.effects.CardEffectRegistry;
import oogasalad.model.interpreter.actions.ActionContext;
import oogasalad.model.interpreter.actions.ActionHandler;
import oogasalad.model.interpreter.actions.ActionRegistry;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.Test;

/**
 * Verifies {@link ActionExecutor} can dispatch actions from an injected registry.
 *
 * @author Allen Yao
 */
class ActionExecutorRegistryTest {

  @Test
  void execute_CustomRegisteredAction_DispatchesWithoutExecutorChange() {
    GameState state = newState();
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);
    ActionRegistry registry = new ActionRegistry();
    registry.register(new ActionHandler() {
      @Override
      public String id() {
        return "customSet";
      }

      @Override
      public void execute(ActionContext ctx, Map<String, Object> params) {
        ctx.state().setVariable("handled", ctx.resolveString(params.get("value")));
      }
    });

    ActionExecutor executor = new ActionExecutor(
        state,
        evaluator,
        new CardEffectEngine(CardEffectRegistry.withBuiltins()),
        step -> {},
        registry);

    executor.execute(new Step.Action("customSet", Map.of("value", "hello")));

    assertEquals("hello", state.getVariable("handled"));
    assertTrue(executor.canExecute("customSet"));
  }

  private static GameState newState() {
    GameDefinition def = new GameDefinition(
        Map.of(),
        Map.of(),
        new LinkedHashMap<>(Map.of(
            "hand", new ZoneDefinition("hand", null, Map.of(), "stack", true))),
        Map.of(),
        new PlayerDefinition(null, "Player", "human", 0),
        new LinkedHashMap<>(),
        List.of(),
        Map.of());
    return new GameState(def, List.of("Alice"), new Random(0));
  }
}
