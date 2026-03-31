package oogasalad.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import oogasalad.model.engine.EventListener;
import oogasalad.model.engine.EventPublisher;
import oogasalad.model.engine.GameEvent;
import oogasalad.model.engine.StateListener;
import oogasalad.model.engine.StatePublisher;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GameTable;
import oogasalad.model.table.RulesTableState;
import org.junit.jupiter.api.Test;

class GameControllerTest {

  @Test
  void constructorRegistersControllerAsStateAndEventListener() {
    StubStatePublisher statePublisher = new StubStatePublisher();
    StubEventPublisher eventPublisher = new StubEventPublisher();

    GameController controller = new GameController(statePublisher, eventPublisher);

    assertNotNull(controller.latestState());
    assertEquals(1, statePublisher.listeners.size());
    assertSame(controller, statePublisher.listeners.get(0));
    assertEquals(1, eventPublisher.listeners.size());
    assertSame(controller, eventPublisher.listeners.get(0));
  }

  @Test
  void handleActionForwardsActionToStatePublisher() {
    StubStatePublisher statePublisher = new StubStatePublisher();
    StubEventPublisher eventPublisher = new StubEventPublisher();
    GameController controller = new GameController(statePublisher, eventPublisher);
    GameAction action = GameAction.of(ActionType.DEAL, "P1");

    controller.handleAction(action);

    assertSame(action, statePublisher.lastAction);
  }

  @Test
  void listenerCallbacksUpdateLatestSnapshots() {
    StubStatePublisher statePublisher = new StubStatePublisher();
    StubEventPublisher eventPublisher = new StubEventPublisher();
    GameController controller = new GameController(statePublisher, eventPublisher);
    GameTable state = new RulesTableState(List.of("P1"), 500);
    GameEvent event = GameEvent.of(GameEvent.Type.AWAITING_NEXT_ACTION, "waiting");

    controller.updateState(state);
    controller.onEvent(event);

    assertSame(state, controller.latestState());
    assertSame(event, controller.latestEvent());
  }

  @Test
  void updateState_notifiesRegisteredStateObservers() {
    StubStatePublisher statePublisher = new StubStatePublisher();
    StubEventPublisher eventPublisher = new StubEventPublisher();
    GameController controller = new GameController(statePublisher, eventPublisher);
    GameTable state = new RulesTableState(List.of("P1"), 500);
    AtomicInteger calls = new AtomicInteger();

    controller.addStateObserver(ignored -> calls.incrementAndGet());
    controller.updateState(state);

    assertEquals(1, calls.get());
  }

  @Test
  void removeEventObserver_stopsEventNotifications() {
    StubStatePublisher statePublisher = new StubStatePublisher();
    StubEventPublisher eventPublisher = new StubEventPublisher();
    GameController controller = new GameController(statePublisher, eventPublisher);
    GameEvent event = GameEvent.of(GameEvent.Type.AWAITING_NEXT_ACTION, "waiting");
    AtomicInteger calls = new AtomicInteger();
    var observer = (java.util.function.Consumer<GameEvent>) ignored -> calls.incrementAndGet();

    controller.addEventObserver(observer);
    controller.removeEventObserver(observer);
    controller.onEvent(event);

    assertEquals(0, calls.get());
  }

  private static final class StubStatePublisher implements StatePublisher {
    private final List<StateListener> listeners = new ArrayList<>();
    private final GameTable state = new RulesTableState(List.of("P1"), 1000);
    private GameAction lastAction;

    @Override
    public void addStateListener(StateListener listener) {
      listeners.add(listener);
    }

    @Override
    public void removeStateListener(StateListener listener) {
      listeners.remove(listener);
    }

    @Override
    public GameTable getState() {
      return state;
    }

    @Override
    public void updateAction(GameAction action) {
      lastAction = action;
    }
  }

  private static final class StubEventPublisher implements EventPublisher {
    private final List<EventListener> listeners = new ArrayList<>();

    @Override
    public void addEventListener(EventListener listener) {
      listeners.add(listener);
    }

    @Override
    public void removeEventListener(EventListener listener) {
      listeners.remove(listener);
    }

    @Override
    public void publish(GameEvent event) {}
  }
}
