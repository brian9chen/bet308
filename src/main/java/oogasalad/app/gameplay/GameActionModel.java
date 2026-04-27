package oogasalad.app.gameplay;

import java.util.List;
import java.util.Map;
import oogasalad.model.advice.LLMAdviceResult;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;

/**
 * @author Lydia Jung
 */
public interface GameActionModel {

  GameState viewState();

  boolean isAwaitingInput();

  String pendingPlayerId();

  List<String> allowedActions();

  Map<String, Object> pendingActionInputs();

  void handleAction(String action, Map<String, Object> data);

  ExpressionEvaluator evaluator();

  default boolean supportsLlmAdvice() {
    return evaluator() != null;
  }

  default LLMAdviceResult requestLLMAdvice(String playerId, List<String> legalActions) {
    throw new UnsupportedOperationException("LLM advice is not available in this session mode");
  }
}
