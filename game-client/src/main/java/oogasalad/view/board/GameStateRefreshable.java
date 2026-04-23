package oogasalad.view.board;

import oogasalad.model.runtime.GameState;

/**
 * Implemented by any JavaFX node that can re-render itself from an updated {@link GameState}.
 *
 * <p>Using this interface instead of {@code instanceof} checks means new table-view types can be
 * added without modifying any existing call sites.
 */
public interface GameStateRefreshable {

  /**
   * Re-renders the component to reflect the supplied game state.
   *
   * @param gameState the latest state snapshot
   */
  void refresh(GameState gameState);
}
