package oogasalad.model.engine;

import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GameTable;

/**
 * Publishes coarse-grained game table updates.
 *
 * @author Carrie Hang
 */
public interface StatePublisher {

  /**
   * Registers a state listener.
   *
   * @param listener listener to register
   */
  void addStateListener(StateListener listener);

  /**
   * Removes a previously registered state listener.
   *
   * @param listener listener to remove
   */
  void removeStateListener(StateListener listener);

  /**
   * @return current table state
   */
  GameTable getState();

  /**
   * Applies an action request to the engine flow.
   *
   * @param action requested action
   */
  void updateAction(GameAction action);
}
