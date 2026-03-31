package oogasalad.controller;

import java.util.Objects;
import oogasalad.model.engine.EventListener;
import oogasalad.model.engine.EventPublisher;
import oogasalad.model.engine.GameEvent;
import oogasalad.model.engine.StateListener;
import oogasalad.model.engine.StatePublisher;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GameTable;

/**
 * Receives UI events, calls engine, updates view.
 *
 * @author Carrie Hang
 */
public class GameController implements StateListener, EventListener {

  private final StatePublisher statePublisher;
  private final EventPublisher eventPublisher;
  private GameTable latestState;
  private GameEvent latestEvent;

  /**
   * Wires this controller as a listener and action forwarder.
   *
   * @param statePublisher source of state updates
   * @param eventPublisher source of event updates
   */
  public GameController(StatePublisher statePublisher, EventPublisher eventPublisher) {
    this.statePublisher = Objects.requireNonNull(statePublisher, "statePublisher");
    this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher");
    this.statePublisher.addStateListener(this);
    this.eventPublisher.addEventListener(this);
    this.latestState = statePublisher.getState();
  }

  /**
   * Forwards UI actions to the engine.
   *
   * @param action requested action
   */
  public void handleAction(GameAction action) {
    statePublisher.updateAction(Objects.requireNonNull(action, "action"));
  }

  /**
   * @return most recent observed table state
   */
  public GameTable latestState() {
    return latestState;
  }

  /**
   * @return most recent observed game event, or null if none received yet
   */
  public GameEvent latestEvent() {
    return latestEvent;
  }

  @Override
  public void updateState(GameTable state) {
    this.latestState = Objects.requireNonNull(state, "state");
  }

  @Override
  public void onEvent(GameEvent event) {
    this.latestEvent = Objects.requireNonNull(event, "event");
  }
}
