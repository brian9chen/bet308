package oogasalad.model.engine;

import oogasalad.model.rules.GameTable;

/**
 * Observer for coarse-grained table state updates.
 *
 * @author Carrie Hang
 */
public interface StateListener {

  /**
   * Called when the engine has a new table snapshot to share.
   *
   * @param state latest game table state
   */
  void updateState(GameTable state);
}
