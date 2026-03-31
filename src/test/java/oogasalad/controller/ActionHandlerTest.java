package oogasalad.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import oogasalad.model.engine.GameState;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.view.controls.ActionPanel;
import oogasalad.view.controls.ActionPanelView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

/**
 * Unit tests for {@link ActionHandler}.
 *
 * <p>Uses Mockito to mock {@link ActionPanel} — no JavaFX toolkit required.
 * Tests focus on the handler's routing logic: does it call the right panel
 * methods with the right arguments for each game state?
 */
class ActionHandlerTest {

  @Mock
  private ActionPanelView mockPanel;

  private ActionHandler handler;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    // Object stub for gameController — replace with real type in Part 8
    handler = new ActionHandler(mockPanel, new Object());
  }

  // -----------------------------------------------------------------------
  // wirePanel() — verified implicitly via constructor side effects
  // -----------------------------------------------------------------------

  @Test
  void constructor_wiresActionCallbackOnPanel() {
    // setOnActionSelected must have been called exactly once during construction
    verify(mockPanel, times(1)).setOnActionSelected(any());
  }

  @Test
  void constructor_wiresBetCallbackOnPanel() {
    verify(mockPanel, times(1)).setOnBetPlaced(any());
  }

  // -----------------------------------------------------------------------
  // onGameStateChanged — WAITING state
  // -----------------------------------------------------------------------

  @Test
  void waitingState_showsBetControls() {
    handler.onGameStateChanged(GameState.WAITING, Map.of(
        "availableActions", List.of(ActionType.HIT, ActionType.STAND)
    ));
    verify(mockPanel).showBetControls(true);
  }

  @Test
  void waitingState_callsResetForNewRound() {
    handler.onGameStateChanged(GameState.WAITING, Map.of(
        "availableActions", List.of()
    ));
    verify(mockPanel).resetForNewRound();
  }

  @Test
  void waitingState_updatesAvailableActions() {
    List<ActionType> actions = List.of(ActionType.HIT, ActionType.STAND);
    handler.onGameStateChanged(GameState.WAITING, Map.of("availableActions", actions));
    verify(mockPanel).updateAvailableActions(actions);
  }

  // -----------------------------------------------------------------------
  // onGameStateChanged — non-WAITING states
  // -----------------------------------------------------------------------

  @Test
  void playerTurnState_hidesBetControls() {
    handler.onGameStateChanged(GameState.PLAYER_TURN, Map.of(
        "availableActions", List.of(ActionType.HIT, ActionType.STAND)
    ));
    verify(mockPanel).showBetControls(false);
  }

  @Test
  void playerTurnState_doesNotCallResetForNewRound() {
    handler.onGameStateChanged(GameState.PLAYER_TURN, Map.of(
        "availableActions", List.of(ActionType.HIT)
    ));
    verify(mockPanel, never()).resetForNewRound();
  }

  @Test
  void dealerTurnState_hidesBetControls() {
    handler.onGameStateChanged(GameState.DEALER_TURN, Map.of(
        "availableActions", List.of()
    ));
    verify(mockPanel).showBetControls(false);
  }

  @Test
  void roundOverState_updatesWithEmptyActions() {
    handler.onGameStateChanged(GameState.ROUND_OVER, Map.of(
        "availableActions", List.of()
    ));
    verify(mockPanel).updateAvailableActions(List.of());
  }

  // -----------------------------------------------------------------------
  // extractAvailableActions — null/missing context safety
  // -----------------------------------------------------------------------

  @Test
  void nullContext_doesNotThrow() {
    assertDoesNotThrow(() ->
        handler.onGameStateChanged(GameState.PLAYER_TURN, null)
    );
  }

  @Test
  void nullContext_updatesWithEmptyList() {
    handler.onGameStateChanged(GameState.PLAYER_TURN, null);
    verify(mockPanel).updateAvailableActions(List.of());
  }

  @Test
  void missingActionsKey_updatesWithEmptyList() {
    handler.onGameStateChanged(GameState.PLAYER_TURN, Map.of());
    verify(mockPanel).updateAvailableActions(List.of());
  }

  @Test
  void wrongTypeForActionsKey_updatesWithEmptyList() {
    // Context has the right key but wrong value type — should degrade gracefully
    handler.onGameStateChanged(GameState.PLAYER_TURN, Map.of(
        "availableActions", "not-a-list"
    ));
    verify(mockPanel).updateAvailableActions(List.of());
  }

  @Test
  void emptyActionsList_disablesAllButtons() {
    handler.onGameStateChanged(GameState.PLAYER_TURN, Map.of(
        "availableActions", List.of()
    ));
    verify(mockPanel).updateAvailableActions(List.of());
  }

  @Test
  void typedConstructor_actionCallbackDispatchesGameActionToController() {
    GameController mockController = mock(GameController.class);
    @SuppressWarnings("unchecked")
    Consumer<ActionType>[] captured = new Consumer[1];
    doAnswer(invocation -> {
      captured[0] = invocation.getArgument(0);
      return null;
    }).when(mockPanel).setOnActionSelected(any());
    new ActionHandler(mockPanel, mockController, "You");

    captured[0].accept(ActionType.HIT);

    verify(mockController).handleAction(GameAction.of(ActionType.HIT, "You"));
  }

  @Test
  void typedConstructor_betCallbackDispatchesBetActionToController() {
    GameController mockController = mock(GameController.class);
    @SuppressWarnings("unchecked")
    Consumer<Integer>[] captured = new Consumer[1];
    doAnswer(invocation -> {
      captured[0] = invocation.getArgument(0);
      return null;
    }).when(mockPanel).setOnBetPlaced(any());
    new ActionHandler(mockPanel, mockController, "You");

    captured[0].accept(25);

    verify(mockController).handleAction(
        new GameAction(ActionType.PLACE_BET, "You", Optional.of(25), Optional.empty())
    );
  }

  @Test
  void legacyConstructor_withUnsupportedControllerType_doesNotThrow() {
    @SuppressWarnings("unchecked")
    Consumer<ActionType>[] captured = new Consumer[1];
    doAnswer(invocation -> {
      captured[0] = invocation.getArgument(0);
      return null;
    }).when(mockPanel).setOnActionSelected(any());
    new ActionHandler(mockPanel, "not-a-controller");

    assertDoesNotThrow(() -> captured[0].accept(ActionType.STAND));
  }
}