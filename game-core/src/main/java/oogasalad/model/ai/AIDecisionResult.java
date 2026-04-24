package oogasalad.model.ai;

import java.util.Map;
import java.util.Objects;

/**
 * Immutable result from an AI decision engine. Carries the chosen action name (matching JSON
 * {@code askAction} action strings) and optional key-value data (e.g. raise amounts) that the
 * interpreter will merge into game variables.
 *
 * @param action     the chosen action string (e.g. "call", "fold", "raise", "check")
 * @param actionData additional variables to set (e.g. "raiseAmount" → 200); may be empty
 * @author Brian Chen
 */
public record AIDecisionResult(
    String action,
    Map<String, Object> actionData
) {

  public AIDecisionResult {
    Objects.requireNonNull(action, "action");
    if (actionData == null) {
      actionData = Map.of();
    }
  }

  public static AIDecisionResult of(String action) {
    return new AIDecisionResult(action, Map.of());
  }

  public static AIDecisionResult withData(String action, Map<String, Object> data) {
    return new AIDecisionResult(action, data);
  }
}
