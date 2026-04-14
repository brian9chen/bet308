package oogasalad.model.ai;

import java.util.List;
import java.util.Objects;

/**
 * Hardcoded fallback AI: always calls if possible, checks if there's nothing to call,
 * otherwise picks the first legal action. Used as the default until a real LLM API key
 * is configured.
 *
 * @author Brian Chen
 */
public class AlwaysCallEngine implements AIDecisionEngine {

  @Override
  public AIDecisionResult decideAction(
      GameContext context, HandActionLog actionLog, List<String> legalActions) {
    Objects.requireNonNull(context, "context");
    Objects.requireNonNull(legalActions, "legalActions");
    if (legalActions.isEmpty()) {
      throw new IllegalArgumentException("No legal actions available");
    }
    return AIDecisionResult.of(pickAction(legalActions));
  }

  private String pickAction(List<String> legalActions) {
    if (legalActions.contains("call")) {
      return "call";
    }
    if (legalActions.contains("check")) {
      return "check";
    }
    return legalActions.getFirst();
  }
}
