package oogasalad.model.ai;

import java.util.List;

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
   * the hand's action history, and the set of legal action names.
   *
   * @param context      snapshot of the current game state
   * @param actionLog    chronological record of all actions this hand
   * @param legalActions the action name strings the engine says are valid (e.g. "fold","call","raise")
   * @return a result containing the chosen action name and any associated data
   */
  AIDecisionResult decideAction(GameContext context, HandActionLog actionLog, List<String> legalActions);
}
