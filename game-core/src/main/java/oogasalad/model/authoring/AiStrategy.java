package oogasalad.model.authoring;

import java.util.Map;

/**
 * Declarative AI strategy that replaces inline AI decision-making logic in phase steps. The engine
 * uses this to automatically choose actions for AI players without requiring separate if/else
 * branches in the gameflow.
 *
 * @param type strategy algorithm name (e.g. "thresholdHit", "handScoreThreshold", "priorityMatch")
 * @param params strategy-specific parameters
 * @author Michael Lei
 */
public record AiStrategy(
    String type,
    Map<String, Object> params
) {

  /** Convenience accessor for a string parameter. */
  public String stringParam(String key, String defaultValue) {
    Object val = params == null ? null : params.get(key);
    return val instanceof String s ? s : defaultValue;
  }

  /** Convenience accessor for an integer parameter. */
  public int intParam(String key, int defaultValue) {
    Object val = params == null ? null : params.get(key);
    if (val instanceof Number n) {
      return n.intValue();
    }
    return defaultValue;
  }

  /** Convenience accessor for a double parameter. */
  public double doubleParam(String key, double defaultValue) {
    Object val = params == null ? null : params.get(key);
    if (val instanceof Number n) {
      return n.doubleValue();
    }
    return defaultValue;
  }
}
