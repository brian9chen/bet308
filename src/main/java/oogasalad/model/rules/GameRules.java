package oogasalad.model.rules;

import java.util.List;
import java.util.Random;

/**
 * Pluggable rules for a card game. Implementations use policy objects so variants can be swapped
 * without changing the engine.
 *
 * @author Michael Lei
 */
public interface GameRules {

  /**
   * Stable rules identifier.
   *
   * @return game id string
   */
  String gameId();

  /**
   * Builds or replaces the draw pile before a round or session.
   *
   * @param state table state; shoe may be replaced
   * @param random entropy for shuffling
   */
  void setupTable(GameTable state, Random random);

  /**
   * Whether the action is legal in the current phase for the acting player.
   *
   * @param action the attempted action
   * @param state current table state
   * @return validation result
   */
  ValidationResult validateAction(GameAction action, GameTable state);

  /**
   * Applies a previously validated action and mutates state.
   *
   * @param action the action to apply
   * @param state table state to mutate
   */
  void applyAction(GameAction action, GameTable state);

  /**
   * Finalizes scoring and payouts when a round ends. Safe to call again if already resolved.
   *
   * @param state table state
   */
  void resolveRound(GameTable state);

  /**
   * Returns the gameplay actions currently legal for the given player. Implementations should
   * derive this from the current phase and table state rather than hardcoding in the view layer.
   *
   * @param playerId the player to query
   * @param state    current table state
   * @return unmodifiable list of legal action types (empty if none)
   */
  default List<ActionType> availableActions(String playerId, GameTable state) {
    return List.of();
  }

  /**
   * Minimum cards the shoe needs for another deal. The engine uses this to decide whether to
   * reshuffle when re-entering the betting phase. Return 0 to opt out of auto-reshuffle.
   *
   * @param state current table state
   * @return minimum card count needed for a deal
   */
  default int minCardsForDeal(GameTable state) {
    return 0;
  }
}
