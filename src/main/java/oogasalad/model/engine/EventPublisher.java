package oogasalad.model.engine;

/**
 * Publishes fine-grained game events.
 *
 * @author Carrie Hang
 */
public interface EventPublisher {

  /**
   * Registers an event listener.
   *
   * @param listener listener to register
   */
  void addEventListener(EventListener listener);

  /**
   * Removes a previously registered event listener.
   *
   * @param listener listener to remove
   */
  void removeEventListener(EventListener listener);

  /**
   * Publishes a game event to listeners.
   *
   * @param event event to publish
   */
  void publish(GameEvent event);
}
