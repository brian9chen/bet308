package oogasalad.model.ai.llm;

import java.util.List;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;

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

  /**
   * Parses an LLM response into a structured decision result. Game-specific implementations
   * handle extracting action data (e.g. raise amounts for poker, card IDs for UNO).
   *
   * <p>The default implementation matches the first legal action found in the response text
   * and returns it without additional data.
   *
   * @param response     raw LLM response text
   * @param legalActions the legal action strings
   * @return parsed result, or {@code null} if the response could not be parsed
   */
  default AIDecisionResult parseResponse(String response, List<String> legalActions) {
    if (response == null || response.isBlank()) {
      return null;
    }
    String cleaned = response.toLowerCase().trim();
    for (String legal : legalActions) {
      if (cleaned.contains(legal.toLowerCase())) {
        return AIDecisionResult.of(legal);
      }
    }
    return null;
  }
}
