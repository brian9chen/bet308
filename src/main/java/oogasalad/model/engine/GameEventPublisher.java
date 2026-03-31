package oogasalad.model.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Default event publisher implementation owned by the engine.
 *
 * @author Carrie Hang
 */
public class GameEventPublisher implements EventPublisher {

  private final List<EventListener> listeners = new ArrayList<>();

  @Override
  public void addEventListener(EventListener listener) {
    listeners.add(Objects.requireNonNull(listener, "listener"));
  }

  @Override
  public void removeEventListener(EventListener listener) {
    listeners.remove(listener);
  }

  @Override
  public void publish(GameEvent event) {
    Objects.requireNonNull(event, "event");
    // Iterate over a snapshot to avoid concurrent modification if listeners mutate registration.
    List<EventListener> listenersSnapshot = List.copyOf(listeners);
    for (EventListener listener : listenersSnapshot) {
      listener.onEvent(event);
    }
  }
}
