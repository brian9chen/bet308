package oogasalad.model.engine;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;

/**
 * Session abstraction for the player runtime: local {@link AuthoredGameEngine} or a network mirror.
 */
public interface GameplaySession {

  /**
   * Returns the current game state for rendering and rule evaluation.
   *
   * <p>Callers should only invoke this when {@link #hasRenderableState()} returns {@code true}.
   *
   * @return current game state
   */
  GameState gameState();

  /**
   * Returns the expression evaluator bound to the current game state.
   *
   * <p>Callers should only invoke this when {@link #hasRenderableState()} returns {@code true}.
   *
   * @return expression evaluator for the current game state
   */
  ExpressionEvaluator expressionEvaluator();

  /**
   * Returns whether this session currently has state that can be rendered.
   *
   * @return true when {@link #gameState()} and {@link #expressionEvaluator()} are available
   */
  boolean hasRenderableState();

  /**
   * Returns whether the session is waiting for a player action.
   *
   * @return true when a player action is currently required
   */
  boolean isAwaitingInput();

  /**
   * Returns the player id whose action is pending.
   *
   * @return pending player id, or null when no player action is pending
   */
  String pendingPlayerId();

  /**
   * Returns the currently legal action names.
   *
   * @return legal action names, or an empty list when no action is pending
   */
  List<String> allowedActions();

  /**
   * Returns metadata describing inputs required by pending actions.
   *
   * @return action input metadata keyed by action name
   */
  Map<String, Object> pendingActionInputs();

  /**
   * Applies a player action to the session.
   *
   * @param action action name selected by the player
   * @param data input payload for the action, or null when the action has no payload
   */
  void handleAction(String action, Map<String, Object> data);

  /**
   * Registers a listener for game-state updates.
   *
   * @param listener listener invoked when the session publishes a new game state
   */
  void addStateListener(Consumer<GameState> listener);

  /**
   * Releases sockets or background work when leaving the table.
   */
  default void closeSession() {
    // no-op for local engine
  }
}
