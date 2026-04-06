package oogasalad.model.ai;

import java.util.List;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;

/**
 * Strategy interface for AI decision-making. Implementations range from hardcoded heuristics
 * to LLM-backed reasoning engines. Game-agnostic — the {@link GameContext} and
 * {@link HandActionLog} carry all game-specific information.
 *
 * @author Brian Chen
 */
public interface AIDecisionEngine {

  /**
   * Chooses an action for the active AI player given the current game context,
   * the hand's action history, and the set of legal actions.
   *
   * @param context      snapshot of the current game state
   * @param actionLog    chronological record of all actions this hand
   * @param legalActions the actions the rules engine says are valid right now
   * @return a fully formed GameAction ready to be submitted to the engine
   */
  GameAction decideAction(GameContext context, HandActionLog actionLog, List<ActionType> legalActions);
}
