package oogasalad.model.ai;

import java.util.List;
import oogasalad.model.rules.ActionType;

/**
 * Builds a natural-language prompt from game context and action history, ready to be sent
 * to an LLM. Game-specific implementations know how to describe their game's state
 * (poker hands, UNO discard pile, etc.).
 *
 * @author Brian Chen
 */
public interface PromptBuilder {

  /**
   * Constructs a complete prompt string suitable for an LLM API call.
   *
   * @param context      current game state snapshot
   * @param actionLog    chronological action history for this hand
   * @param legalActions the actions the AI is allowed to take right now
   * @return the full prompt text
   */
  String buildPrompt(GameContext context, HandActionLog actionLog, List<ActionType> legalActions);
}
