package oogasalad.model.interpreter.turn;

import oogasalad.model.authoring.AiStrategy;
import oogasalad.model.authoring.TurnStructure;

/**
 * Executes one authored AI turn strategy.
 *
 * @author Allen Yao
 */
public interface TurnAiStrategyHandler {

  /**
   * Returns the authored strategy type handled by this object.
   *
   * @return strategy type id
   */
  String type();

  /**
   * Chooses and executes a turn action for an AI player.
   *
   * @param ctx turn execution context
   * @param turnStructure active turn structure
   * @param ai authored AI strategy
   * @param playerId AI player id
   * @return chosen action name, or empty string when no action was taken
   */
  String execute(
      TurnExecutionContext ctx, TurnStructure turnStructure, AiStrategy ai, String playerId);
}
