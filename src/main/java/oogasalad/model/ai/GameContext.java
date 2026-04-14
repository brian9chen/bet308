package oogasalad.model.ai;

import java.util.List;
import java.util.Map;

/**
 * Read-only snapshot of game state relevant to an AI decision. Game-specific implementations
 * capture whatever information the AI needs (cards, pot, stacks, phase, etc.).
 *
 * <p>Designed to be game-agnostic at this level — poker, UNO, blackjack implementations
 * each provide their own concrete context.
 *
 * @author Brian Chen
 */
public interface GameContext {

  /**
   * @return the game type identifier (e.g. "poker", "uno")
   */
  String gameType();

  /**
   * @return the seat ID of the AI player who must act
   */
  String activePlayerId();

  /**
   * @return current game phase as a human-readable string
   */
  String currentPhase();

  /**
   * @return ordered list of all seat IDs at the table
   */
  List<String> allPlayerIds();

  /**
   * @return map of player ID to their current chip/point balance
   */
  Map<String, Integer> playerBalances();

  /**
   * @return a structured text summary of the visible game state, suitable for embedding in a prompt
   */
  String toPromptFragment();

  /**
   * Label for a seat in hand-action history (and similar), so prompts do not use ambiguous ids like
   * {@code "You"} for the human when the reader is the LLM seat.
   *
   * @param playerId runtime seat id from the action log
   * @return display name for prompts
   */
  default String actionHistoryActorLabel(String playerId) {
    if (playerId == null) {
      return "Unknown";
    }
    if ("You".equalsIgnoreCase(playerId.trim())) {
      return "Human player";
    }
    return playerId;
  }
}
