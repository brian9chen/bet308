package oogasalad.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link Observable}.
 *
 * @author Allen Yao
 */
class ObservableTest {

  @Test
  void notifyObservers_callsAllRegisteredObservers() {
    Observable<Integer> observable = new Observable<>();
    AtomicInteger first = new AtomicInteger();
    AtomicInteger second = new AtomicInteger();

    observable.addObserver(first::set);
    observable.addObserver(second::set);
    observable.notifyObservers(7);

    assertEquals(7, first.get());
    assertEquals(7, second.get());
  }

  @Test
  void removeObserver_stopsReceivingUpdates_negativeCase() {
    Observable<Integer> observable = new Observable<>();
    AtomicInteger called = new AtomicInteger();
    var observer = (java.util.function.Consumer<Integer>) value -> called.incrementAndGet();

    observable.addObserver(observer);
    observable.removeObserver(observer);
    observable.notifyObservers(42);

    assertEquals(0, called.get());
  }

}
