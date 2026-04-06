package oogasalad.controller;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.view.controls.ActionPanel;
import oogasalad.view.controls.ActionPanelView;

/**
 * @author andrewli
 * Mediator between {@link ActionPanel} (view) and {@code GameController} (Part 8).
 *
 * <p>{@code ActionHandler} has two responsibilities:
 * <ol>
 *   <li><strong>Inbound (engine → view):</strong> Implements the Observer callback
 *       ({@code onGamePhaseChanged}) so it can receive phase updates from
 *       {@code GameEngine}. On each update it extracts the available actions from
 *       the context map and tells {@link ActionPanel} which buttons to enable.</li>
 *   <li><strong>Outbound (view → controller):</strong> Listens to button events
 *       from {@link ActionPanel} and forwards them as {@link ActionType} or bet-amount
 *       values to {@code GameController}.</li>
 * </ol>
 *
 * <p>This class owns <strong>no game logic</strong>. It does not decide which
 * actions are legal — it only relays what the engine reports and what the user
 * clicks.
 *
 * <h2>Integration notes (Sprint 1 TODOs)</h2>
 * <ul>
 *   <li>This class should implement the finalized engine listener interface once
 *       {@code Observable.java} (Part 8) is available. See the TODO below.</li>
 *   <li>It should be registered as an observer on {@code GameEngine} at wiring
 *       time inside {@code GameController} or {@code Main}.</li>
 *   <li>The context map key {@code "availableActions"} must match whatever key
 *       Part 2 (GameEngine) populates in its observer notification.</li>
 * </ul>
 *
 * <p><strong>Expected context map keys from GameEngine:</strong>
 * <ul>
 *   <li>{@code "availableActions"} → {@code List<Action>}</li>
 * </ul>
 */

// TODO (Part 8 integration): Add concrete engine listener implementation
//  once Observable.java is available. The onGamePhaseChanged signature below
//  already matches the agreed contract:
//  void onGamePhaseChanged(GamePhase phase, Map<String, Object> context)
public class ActionHandler {

  // -----------------------------------------------------------------------
  // Context map key — must match GameEngine's outbound contract (Part 2)
  // -----------------------------------------------------------------------

  /**
   * Key used to retrieve the list of legal actions from the observer context map.
   * Must match the key populated by {@code GameEngine} in Part 2.
   */
  private static final String CTX_AVAILABLE_ACTIONS = "availableActions";

  // -----------------------------------------------------------------------
  // Dependencies
  // -----------------------------------------------------------------------

  /** The view this handler drives. */
  private final ActionPanelView actionPanel;

  /**
   * The controller that processes player actions and bet placements.
   *
   * TODO (Part 8 integration): Replace {@code Object} with the real
   * {@code GameController} type once Part 8's interface is defined.
   * Expected calls:
   *   controller.handleAction(Action)
   *   controller.handleBet(int)
   */
  private final GameController gameController;
  private final String playerId;

  // -----------------------------------------------------------------------
  // Constructor
  // -----------------------------------------------------------------------

  /**
   * Constructs an {@code ActionHandler}, wires the panel's button callbacks
   * to this handler's dispatch methods, and registers this handler as an
   * observer on the game engine.
   *
   * @param actionPanel    the {@link ActionPanel} view to drive; must not be {@code null}
   * @param gameController the controller to forward actions to; must not be {@code null}
   *
   * TODO (Part 8 integration): Change {@code Object gameController} to
   *  {@code GameController gameController} and uncomment the observer
   *  registration call below.
   */
  public ActionHandler(ActionPanelView actionPanel, Object gameController) {
    this(actionPanel, asController(gameController), "P1");
  }

  /**
   * Constructs an action handler backed by the real game controller integration.
   *
   * @param actionPanel panel view that emits user actions
   * @param gameController controller that forwards actions to the engine
   * @param playerId active UI player id used in generated {@link GameAction} requests
   */
  public ActionHandler(
      ActionPanelView actionPanel, GameController gameController, String playerId
  ) {
    this.actionPanel = Objects.requireNonNull(actionPanel, "actionPanel");
    this.gameController = gameController;
    this.playerId = Objects.requireNonNull(playerId, "playerId");

    wirePanel();

    // TODO (Part 2/8 integration): Register this handler as an observer.
    // Something like:
    //   gameEngine.addObserver(this);
    // This requires access to the GameEngine instance, which GameController
    // (Part 8) should provide at wiring time.
  }

  // -----------------------------------------------------------------------
  // Observer callback (inbound: engine → view)
  // -----------------------------------------------------------------------

  /**
   * Called by {@code GameEngine} whenever the game state changes.
   *
   * <p>Extracts the list of currently available actions from {@code context}
   * and updates {@link ActionPanel} accordingly. Also manages bet control
   * visibility based on the current {@link GamePhase}.
   *
   * <p>This method matches the agreed Observer contract:
   * {@code void onGamePhaseChanged(GamePhase phase, Map<String, Object> context)}
   *
   * @param phase   the new game phase; must not be {@code null}
   * @param context a map of supplementary data from the engine;
   *                expected to contain key {@value #CTX_AVAILABLE_ACTIONS}
   *                mapped to a {@code List<Action>}
   *
   * TODO (Part 8 integration): Add {@code @Override} once this class
   *  declares the finalized engine listener interface.
   */
  public void onGamePhaseChanged(GamePhase phase, Map<String, Object> context) {
    List<ActionType> availableActions = extractAvailableActions(context);
    actionPanel.updateAvailableActions(availableActions);

    // Show bet controls only during betting.
    boolean isBettingPhase = (phase == GamePhase.BETTING);
    actionPanel.showBetControls(isBettingPhase);

    // Reset the full panel UI at the start of each new round
    if (phase == GamePhase.BETTING) {
      actionPanel.resetForNewRound();
    }
  }

  // -----------------------------------------------------------------------
  // Outbound dispatch methods (view → controller)
  // -----------------------------------------------------------------------

  /**
   * Dispatches a gameplay action (Hit, Stand, Double Down) to the controller.
   *
   * <p>Triggered by button clicks registered in {@link #wirePanel()}.
   *
   * @param action the {@link ActionType} selected by the player; must not be {@code null}
   *
   * TODO (Part 8 integration): Replace the cast + reflection-style call with
   *  a typed {@code gameController.handleAction(action)} once GameController
   *  interface is available.
   */
  private void dispatchAction(ActionType action) {
    if (gameController == null) {
      System.out.printf("[ActionHandler] Dispatching action: %s%n", action);
      return;
    }
    if (action == ActionType.RAISE) {
      int raiseAmount = actionPanel.currentBetAmount();
      gameController.handleAction(GameAction.raise(playerId, raiseAmount));
    } else {
      gameController.handleAction(GameAction.of(action, playerId));
    }
  }

  /**
   * Dispatches a bet placement to the controller.
   *
   * <p>Triggered by the Place Bet button in {@link #wirePanel()}.
   *
   * @param amount the bet amount in chips; expected to be within [MIN_BET, MAX_BET]
   *               as validated by {@link ActionPanel}
   *
   * TODO (Part 8 integration): Replace the placeholder log with
   *  gameController.handleBet(amount);
   */
  private void dispatchBet(int amount) {
    if (gameController == null) {
      System.out.printf("[ActionHandler] Dispatching bet: %d chips%n", amount);
      return;
    }
    gameController.handleAction(GameAction.bet(playerId, amount));
  }

  // -----------------------------------------------------------------------
  // Private helpers
  // -----------------------------------------------------------------------

  /**
   * Registers this handler's dispatch methods as callbacks on {@link ActionPanel}.
   * Called once during construction.
   */
  private void wirePanel() {
    actionPanel.setOnActionSelected(this::dispatchAction);
    actionPanel.setOnBetPlaced(this::dispatchBet);
  }

  private static GameController asController(Object maybeController) {
    if (maybeController instanceof GameController controller) {
      return controller;
    }
    return null;
  }

  /**
   * Safely extracts the {@code List<Action>} from the observer context map.
   *
   * <p>Returns an empty list if the key is absent or the value is not a
   * {@code List<Action>}, preventing a crash if the engine omits the key
   * during transitional states.
   *
   * @param context the context map from the game engine observer callback
   * @return the available actions, or an empty list if unavailable
   */
  @SuppressWarnings("unchecked")
  private List<ActionType> extractAvailableActions(Map<String, Object> context) {
    if (context == null) {
      return List.of();
    }
    Object raw = context.get(CTX_AVAILABLE_ACTIONS);
    if (raw instanceof List<?> list) {
      // Safe: runtime contract with GameEngine guarantees List<Action>
      return (List<ActionType>) list;
    }
    return List.of();
  }
}