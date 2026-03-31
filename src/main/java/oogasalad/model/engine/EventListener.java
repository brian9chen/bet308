package oogasalad.model.engine;

/**
 * Observer for fine-grained game events.
 *
 * @author Carrie Hang
 */
public interface EventListener {

  /**
   * Called whenever the engine publishes an event.
   *
   * @param event published game event
   */
  void onEvent(GameEvent event);
}
