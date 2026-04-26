package oogasalad.model.interpreter.turn;

import oogasalad.model.authoring.TurnStructure;

/**
 * Evaluates one authored turn-structure win condition type.
 *
 * @author Allen Yao
 */
public interface TurnWinConditionHandler {

  /**
   * Returns the authored win-condition type handled by this object.
   *
   * @return win-condition type id
   */
  String type();

  /**
   * Checks and applies the win condition for the current player.
   *
   * @param ctx turn execution context
   * @param condition authored win condition
   * @param playerId acting player id
   * @param handZone runtime hand zone id for the player
   */
  void check(
      TurnExecutionContext ctx,
      TurnStructure.WinCondition condition,
      String playerId,
      String handZone);
}
