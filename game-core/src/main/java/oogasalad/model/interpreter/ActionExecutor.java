package oogasalad.model.interpreter;

import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import oogasalad.model.authoring.Step;
import oogasalad.model.authoring.TurnStructure;
import oogasalad.model.engine.effects.CardEffectEngine;
import oogasalad.model.engine.effects.CardEffectRegistry;
import oogasalad.model.engine.effects.CardEffectTrigger;
import oogasalad.model.interpreter.actions.ActionContext;
import oogasalad.model.interpreter.actions.ActionHandler;
import oogasalad.model.interpreter.actions.ActionRegistry;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;

/**
 * Executes authored game actions against the runtime {@link GameState}. Dispatch is registry-based:
 * adding a runtime action means registering an {@link ActionHandler}, not editing this executor.
 *
 * @author Michael Lei
 */
public class ActionExecutor {

  private static final Consumer<Step> NO_OP_ENQUEUER = step -> {};

  private final ActionRegistry actionRegistry;
  private final ActionContext actionContext;

  /**
   * Convenience constructor that installs default card-effect and action registries.
   */
  public ActionExecutor(GameState state, ExpressionEvaluator evaluator) {
    this(state, evaluator, new CardEffectEngine(CardEffectRegistry.withBuiltins()), NO_OP_ENQUEUER);
  }

  /**
   * Creates an executor with the standard built-in action registry.
   */
  public ActionExecutor(
      GameState state,
      ExpressionEvaluator evaluator,
      CardEffectEngine cardEffectEngine,
      Consumer<Step> stepEnqueuer) {
    this(state, evaluator, cardEffectEngine, stepEnqueuer, ActionRegistry.withBuiltins());
  }

  /**
   * Creates an executor with an injected action registry for extensions and tests.
   */
  public ActionExecutor(
      GameState state,
      ExpressionEvaluator evaluator,
      CardEffectEngine cardEffectEngine,
      Consumer<Step> stepEnqueuer,
      ActionRegistry actionRegistry) {
    this.actionRegistry = Objects.requireNonNull(actionRegistry, "actionRegistry");
    this.actionContext =
        new ActionContext(state, evaluator, cardEffectEngine, this, stepEnqueuer);
  }

  /**
   * Replaces the step enqueuer used when dispatching card effects.
   */
  public void setStepEnqueuer(Consumer<Step> stepEnqueuer) {
    actionContext.setStepEnqueuer(stepEnqueuer == null ? NO_OP_ENQUEUER : stepEnqueuer);
  }

  /**
   * Executes an action step. The parameter values should already have string interpolation applied.
   */
  public void execute(Step.Action step) {
    String action = step.action();
    Map<String, Object> raw = step.params();
    actionRegistry.require(action).execute(actionContext, raw);
  }

  /**
   * @return true when this executor has a handler for {@code action}
   */
  public boolean canExecute(String action) {
    return actionRegistry.contains(action);
  }

  /**
   * Executes a draw action from a turn-structure draw spec into a target zone.
   */
  public void executeTurnDraw(TurnStructure.DrawSpec drawSpec, String toZone) {
    actionContext.executeTurnDraw(drawSpec, toZone);
  }

  /**
   * Resolves {@code onPlay} effects for the top card of {@code zoneId}.
   */
  public void resolveCardEffects(String zoneId) {
    actionContext.resolveCardEffects(zoneId);
  }

  /**
   * Dispatches the effect declared for {@code card}'s rank through the card-effect engine.
   */
  public void fireCardEffect(
      CardInstance card,
      CardEffectTrigger trigger,
      String sourceZoneId,
      String targetZoneId) {
    actionContext.fireCardEffect(card, trigger, sourceZoneId, targetZoneId);
  }
}
