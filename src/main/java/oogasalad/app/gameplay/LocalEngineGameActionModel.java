package oogasalad.app.gameplay;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.advice.LLMAdviceResult;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;

/**
 * @author Lydia Jung
 */
public final class LocalEngineGameActionModel implements GameActionModel {

  private final AuthoredGameEngine engine;

  public LocalEngineGameActionModel(AuthoredGameEngine engine) {
    this.engine = Objects.requireNonNull(engine, "engine");
  }

  @Override
  public GameState viewState() {
    return engine.gameState();
  }

  @Override
  public boolean isAwaitingInput() {
    return engine.isAwaitingInput();
  }

  @Override
  public String pendingPlayerId() {
    return engine.pendingPlayerId();
  }

  @Override
  public List<String> allowedActions() {
    return engine.allowedActions();
  }

  @Override
  public Map<String, Object> pendingActionInputs() {
    return engine.pendingActionInputs();
  }

  @Override
  public void handleAction(String action, Map<String, Object> data) {
    engine.handleAction(action, data);
  }

  @Override
  public ExpressionEvaluator evaluator() {
    return engine.evaluator();
  }

  @Override
  public boolean supportsLlmAdvice() {
    return true;
  }

  @Override
  public LLMAdviceResult requestLLMAdvice(String playerId, List<String> legalActions) {
    return engine.requestLLMAdvice(playerId, legalActions);
  }

  public AuthoredGameEngine engine() {
    return engine;
  }
}
