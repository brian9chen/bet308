package oogasalad.model.interpreter.functions;

import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;

/**
 * Runtime helpers available to expression function handlers.
 *
 * @author Allen Yao
 */
public final class ExpressionFunctionContext {

  private final GameState state;
  private final ExpressionEvaluator evaluator;

  /**
   * Creates a function context for one evaluator.
   *
   * @param state runtime game state
   * @param evaluator owning expression evaluator
   */
  public ExpressionFunctionContext(GameState state, ExpressionEvaluator evaluator) {
    this.state = java.util.Objects.requireNonNull(state, "state");
    this.evaluator = java.util.Objects.requireNonNull(evaluator, "evaluator");
  }

  /**
   * @return runtime game state
   */
  public GameState state() {
    return state;
  }

  /**
   * @return owning evaluator
   */
  public ExpressionEvaluator evaluator() {
    return evaluator;
  }

  /**
   * Resolves a zone-name argument by interpolating string values.
   *
   * @param arg raw function argument
   * @return runtime zone id
   */
  public String resolveZoneName(Object arg) {
    if (arg instanceof String s) {
      return evaluator.interpolate(s);
    }
    return String.valueOf(arg);
  }

  /**
   * Converts a value to a string, using an empty string for null.
   *
   * @param value value to stringify
   * @return string representation
   */
  public String asString(Object value) {
    return value == null ? "" : String.valueOf(value);
  }

  /**
   * Converts a value to a double using evaluator coercion rules.
   *
   * @param value value to convert
   * @return numeric value, or 0 when unparseable
   */
  public double asDouble(Object value) {
    if (value instanceof Number n) {
      return n.doubleValue();
    }
    if (value instanceof String s) {
      try {
        return Double.parseDouble(s);
      } catch (NumberFormatException e) {
        return 0;
      }
    }
    return 0;
  }

  /**
   * Converts a value to an integer using evaluator coercion rules.
   *
   * @param value value to convert
   * @return integer value
   */
  public int asInt(Object value) {
    return (int) asDouble(value);
  }
}
