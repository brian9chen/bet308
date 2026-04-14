package oogasalad.model.ai;

import java.util.List;

/**
 * Builds a natural-language prompt from game context and action history, ready to be sent
 * to an LLM. Game-specific implementations know how to describe their game's state
 * (poker hands, UNO discard pile, etc.).
 *
 * @author Brian Chen
 */
public interface PromptBuilder {

  /**
   * Returns the system-level instructions (persona, decision framework, response format).
   * Sent as the {@code system} role in the LLM API call.
   *
   * @return the system message, or {@code null} if not applicable
   */
  default String buildSystemMessage() {
    return null;
  }

  /**
   * Constructs the user-role prompt string with game state, action history, and legal actions.
   *
   * @param context      current game state snapshot
   * @param actionLog    chronological action history for this hand
   * @param legalActions the action name strings the AI is allowed to take right now
   * @return the user prompt text
   */
  String buildPrompt(GameContext context, HandActionLog actionLog, List<String> legalActions);
}
