package oogasalad.model.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GameTable;
import org.junit.jupiter.api.Test;

class GameEngineTest {

  @Test
  void updateActionInvalidPublishesRejectedEventAndDoesNotNotifyStateListeners() {
    GameEngine engine = new GameEngine(List.of("P1"));
    RecordingStateListener stateListener = new RecordingStateListener();
    RecordingEventListener eventListener = new RecordingEventListener();
    engine.addStateListener(stateListener);
    engine.addEventListener(eventListener);

    engine.updateAction(GameAction.of(ActionType.HIT, "P1"));

    assertEquals(0, stateListener.updateCount);
    assertFalse(eventListener.events.isEmpty());
    assertEquals(GameEvent.Type.ACTION_RECEIVED, eventListener.events.get(0).type());
    assertEquals(GameEvent.Type.ACTION_VALIDATED, eventListener.events.get(1).type());
    assertEquals(GameEvent.Type.ACTION_REJECTED, eventListener.events.get(2).type());
    assertEquals(
        GameEvent.Type.AWAITING_NEXT_ACTION,
        eventListener.events.get(eventListener.events.size() - 1).type());
  }

  @Test
  void updateActionValidAppliesBetAndNotifiesStateAndEvents() {
    GameEngine engine = new GameEngine(List.of("P1"));
    RecordingStateListener stateListener = new RecordingStateListener();
    RecordingEventListener eventListener = new RecordingEventListener();
    engine.addStateListener(stateListener);
    engine.addEventListener(eventListener);

    engine.updateAction(GameAction.bet("P1", 10));

    assertTrue(stateListener.updateCount >= 1);
    assertTrue(
        eventListener.events.stream()
            .anyMatch(event -> event.type() == GameEvent.Type.ACTION_APPLIED));
    assertFalse(
        eventListener.events.stream()
            .anyMatch(event -> event.type() == GameEvent.Type.ACTION_REJECTED));
  }

  private static final class RecordingStateListener implements StateListener {
    private int updateCount;

    @Override
    public void updateState(GameTable state) {
      updateCount++;
    }
  }

  private static final class RecordingEventListener implements EventListener {
    private final List<GameEvent> events = new ArrayList<>();

    @Override
    public void onEvent(GameEvent event) {
      events.add(event);
    }
  }
}
