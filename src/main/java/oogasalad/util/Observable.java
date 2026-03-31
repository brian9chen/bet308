package oogasalad.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Lightweight generic observer utility used for integration-layer wiring.
 *
 * <p>This class intentionally stays small: callers register observers and this utility handles
 * fan-out notifications using a snapshot to avoid concurrent modification during callback loops.
 *
 * @param <T> payload type delivered to observers
 * @author Allen Yao
 */
public class Observable<T> {

  private final List<Consumer<T>> observers = new ArrayList<>();

  /**
   * Registers an observer callback.
   *
   * @param observer callback to invoke on each notification
   */
  public void addObserver(Consumer<T> observer) {
    observers.add(Objects.requireNonNull(observer, "observer"));
  }

  /**
   * Removes a previously registered observer callback.
   *
   * @param observer callback to remove
   */
  public void removeObserver(Consumer<T> observer) {
    observers.remove(observer);
  }

  /**
   * Publishes an update to all currently registered observers.
   *
   * @param value payload to deliver
   */
  public void notifyObservers(T value) {
    List<Consumer<T>> snapshot = List.copyOf(observers);
    for (Consumer<T> observer : snapshot) {
      observer.accept(value);
    }
  }
}
