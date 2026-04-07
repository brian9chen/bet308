package oogasalad.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.view.controls.ActionPanelView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

/**
 * Unit tests for {@link ActionHandler}.
 *
 * <p>Uses Mockito to mock {@link ActionPanelView} — no JavaFX toolkit required.
 * Routing from phase/context to {@link ActionPanelView} calls. Constructor wiring is one concern;
 * phase-specific side effects another; degraded context maps another.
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
  // Constructor wiring
  // -----------------------------------------------------------------------

  @Test
  void constructor_wiresActionAndBetCallbacksOnPanel() {
    verify(mockPanel, times(1)).setOnActionSelected(any());
    verify(mockPanel, times(1)).setOnBetPlaced(any());
  }

  // -----------------------------------------------------------------------
  // onGamePhaseChanged — BETTING phase
  // -----------------------------------------------------------------------

  @Test
  void waitingState_showsBetControls() {
    handler.onGamePhaseChanged(GamePhase.BETTING, Map.of(
        "availableActions", List.of(ActionType.HIT, ActionType.STAND)
    ));
    verify(mockPanel).showBetControls(true);
  }

  @Test
  void waitingState_callsResetForNewRound() {
    handler.onGamePhaseChanged(GamePhase.BETTING, Map.of(
        "availableActions", List.of()
    ));
    verify(mockPanel).resetForNewRound();
  }

  @Test
  void waitingState_updatesAvailableActions() {
    List<ActionType> actions = List.of(ActionType.HIT, ActionType.STAND);
    handler.onGamePhaseChanged(GamePhase.BETTING, Map.of("availableActions", actions));
    verify(mockPanel).updateAvailableActions(actions);
  }

  // -----------------------------------------------------------------------
  // onGamePhaseChanged — non-BETTING phases
  // -----------------------------------------------------------------------

  @Test
  void playerTurnState_hidesBetControls() {
    handler.onGamePhaseChanged(GamePhase.PLAYING, Map.of(
        "availableActions", List.of(ActionType.HIT, ActionType.STAND)
    ));
    verify(mockPanel).showBetControls(false);
  }

  @Test
  void playerTurnState_doesNotCallResetForNewRound() {
    handler.onGamePhaseChanged(GamePhase.PLAYING, Map.of(
        "availableActions", List.of(ActionType.HIT)
    ));
    verify(mockPanel, never()).resetForNewRound();
  }

  @Test
  void dealerTurnState_hidesBetControls() {
    handler.onGamePhaseChanged(GamePhase.DEALER, Map.of(
        "availableActions", List.of()
    ));
    verify(mockPanel).showBetControls(false);
  }

  @Test
  void roundOverState_updatesWithEmptyActions() {
    handler.onGamePhaseChanged(GamePhase.ROUND_COMPLETE, Map.of(
        "availableActions", List.of()
    ));
    verify(mockPanel).updateAvailableActions(List.of());
  }

  // -----------------------------------------------------------------------
  // Degraded context → empty available-actions list (PLAYING phase)
  // -----------------------------------------------------------------------

  static Stream<Arguments> playingPhaseContextsYieldingEmptyActions() {
    return Stream.of(
        Arguments.of((Map<String, Object>) null, "null context"),
        Arguments.of(Map.of(), "missing availableActions key"),
        Arguments.of(
            Map.of("availableActions", "not-a-list"), "wrong type for availableActions"),
        Arguments.of(Map.of("availableActions", List.of()), "explicit empty action list"));
  }

  @ParameterizedTest(name = "{1}")
  @MethodSource("playingPhaseContextsYieldingEmptyActions")
  void playingPhase_degradedContext_updatesWithEmptyActions(
      Map<String, Object> context, String ignoredLabel) {
    assertDoesNotThrow(() -> handler.onGamePhaseChanged(GamePhase.PLAYING, context));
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