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

  GameState gameState();

  ExpressionEvaluator expressionEvaluator();

  boolean hasRenderableState();

  boolean isAwaitingInput();

  String pendingPlayerId();

  List<String> allowedActions();

  Map<String, Object> pendingActionInputs();

  void handleAction(String action, Map<String, Object> data);

  void addStateListener(Consumer<GameState> listener);

  /** Release sockets or background work when leaving the table. */
  default void closeSession() {
    // no-op for local engine
  }
}
