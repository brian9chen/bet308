package oogasalad.model.engine.effects;

import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import oogasalad.model.authoring.Step;
import oogasalad.model.interpreter.ActionExecutor;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;

/**
 * Immutable bundle of everything a {@link CardEffectHandler} needs to execute one effect:
 *
 * <ul>
 *   <li><b>Event facts</b>: the {@link CardEffectTrigger trigger} that fired, the {@link
 *       CardInstance card} responsible, the acting player id, and the source/target zones
 *       involved in the move that fired the trigger.
 *   <li><b>Authored parameters</b>: the {@link #effectParams} map for the specific {@code
 *       EffectDescriptor} being executed (already validated by {@link CardEffectValidator} when the
 *       engine routes through one).
 *   <li><b>Runtime hooks</b>: {@link GameState}, {@link ExpressionEvaluator}, and {@link
 *       ActionExecutor} for handlers that delegate to existing infrastructure, plus a {@link
 *       #stepEnqueuer} for handlers that need to inject a follow-up step (e.g. an {@code askAction}
 *       for color choice). The enqueuer is a no-op by default so unit tests don't need a real
 *       interpreter — Phase B wires it to {@code GameflowInterpreter}.
 * </ul>
 *
 * <p>Constructed by callers (the engine, or its tests) and passed wholesale to handlers; handlers
 * never reach across abstraction boundaries to find these collaborators themselves.
 */
public record CardEffectContext(
    CardEffectTrigger trigger,
    CardInstance card,
    String actingPlayerId,
    String sourceZoneId,
    String targetZoneId,
    Map<String, Object> effectParams,
    GameState state,
    ExpressionEvaluator evaluator,
    ActionExecutor executor,
    Consumer<Step> stepEnqueuer
) {

  private static final Consumer<Step> NO_OP_ENQUEUER = step -> {};

  public CardEffectContext {
    Objects.requireNonNull(trigger, "trigger");
    Objects.requireNonNull(state, "state");
    Objects.requireNonNull(evaluator, "evaluator");
    effectParams = effectParams == null ? Map.of() : Map.copyOf(effectParams);
    stepEnqueuer = stepEnqueuer == null ? NO_OP_ENQUEUER : stepEnqueuer;
  }

  /** Returns the raw parameter value or {@code null} when missing. */
  public Object param(String key) {
    return effectParams.get(key);
  }

  /**
   * Returns the parameter as a string, falling back to {@code defaultValue} when missing or null.
   * Numeric and boolean values are stringified via {@link String#valueOf(Object)}.
   */
  public String stringParam(String key, String defaultValue) {
    Object v = effectParams.get(key);
    return v == null ? defaultValue : String.valueOf(v);
  }

  /**
   * Returns the parameter as an int. Accepts {@link Number} and numeric strings; falls back to
   * {@code defaultValue} when missing, null, or unparseable.
   */
  public int intParam(String key, int defaultValue) {
    Object v = effectParams.get(key);
    if (v instanceof Number n) {
      return n.intValue();
    }
    if (v instanceof String s) {
      try {
        return (int) Double.parseDouble(s.trim());
      } catch (NumberFormatException ignored) {
        return defaultValue;
      }
    }
    return defaultValue;
  }

  /**
   * Returns the parameter as a boolean. Accepts {@link Boolean} and case-insensitive
   * {@code "true"}/{@code "false"} strings; otherwise returns {@code defaultValue}.
   */
  public boolean booleanParam(String key, boolean defaultValue) {
    Object v = effectParams.get(key);
    if (v instanceof Boolean b) {
      return b;
    }
    if (v instanceof String s) {
      String t = s.trim();
      if ("true".equalsIgnoreCase(t)) {
        return true;
      }
      if ("false".equalsIgnoreCase(t)) {
        return false;
      }
    }
    return defaultValue;
  }

  /** Pushes a follow-up step to be executed by the interpreter immediately after the current frame. */
  public void enqueue(Step step) {
    stepEnqueuer.accept(Objects.requireNonNull(step, "step"));
  }
}
