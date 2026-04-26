package oogasalad.model.interpreter.turn;

import java.util.Map;
import oogasalad.model.authoring.TurnStructure;
import oogasalad.model.interpreter.ActionExecutor;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.interpreter.TurnStructureExecutor;
import oogasalad.model.runtime.GameState;

/**
 * Runtime collaborators and narrow executor hooks used by turn handlers.
 *
 * @author Allen Yao
 */
public final class TurnExecutionContext {

  private final GameState state;
  private final ExpressionEvaluator evaluator;
  private final ActionExecutor actionExecutor;
  private final TurnStructureExecutor executor;

  /**
   * Creates a turn execution context.
   *
   * @param state runtime game state
   * @param evaluator expression evaluator
   * @param actionExecutor authored action executor
   * @param executor owning turn executor
   */
  public TurnExecutionContext(
      GameState state,
      ExpressionEvaluator evaluator,
      ActionExecutor actionExecutor,
      TurnStructureExecutor executor) {
    this.state = java.util.Objects.requireNonNull(state, "state");
    this.evaluator = java.util.Objects.requireNonNull(evaluator, "evaluator");
    this.actionExecutor = java.util.Objects.requireNonNull(actionExecutor, "actionExecutor");
    this.executor = java.util.Objects.requireNonNull(executor, "executor");
  }

  /**
   * @return runtime game state
   */
  public GameState state() {
    return state;
  }

  /**
   * @return expression evaluator
   */
  public ExpressionEvaluator evaluator() {
    return evaluator;
  }

  /**
   * @return authored action executor
   */
  public ActionExecutor actionExecutor() {
    return actionExecutor;
  }

  /**
   * Executes a named turn action through the owning executor.
   *
   * @param turnStructure active turn structure
   * @param actionName action id to execute
   * @param playerId acting player id
   * @param actionData action input data
   * @return whether the turn action ends the turn
   */
  public boolean executeTurnAction(
      TurnStructure turnStructure,
      String actionName,
      String playerId,
      Map<String, Object> actionData) {
    return executor.executeTurnAction(turnStructure, actionName, playerId, actionData);
  }

  /**
   * Executes the default AI behavior: choose the first action that ends the turn.
   *
   * @param turnStructure active turn structure
   * @param playerId AI player id
   * @return chosen action id, or empty string when none is available
   */
  public String executeDefaultAi(TurnStructure turnStructure, String playerId) {
    for (Map.Entry<String, TurnStructure.TurnAction> entry :
        turnStructure.turnActions().entrySet()) {
      if (entry.getValue().endsTurn()) {
        executeTurnAction(turnStructure, entry.getKey(), playerId, Map.of());
        return entry.getKey();
      }
    }
    return "";
  }
}
