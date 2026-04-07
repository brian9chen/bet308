package oogasalad.model.uno.action;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * One atomic check: read {@code prop} from played and top card, optionally transform with
 * {@link PropertyFunction} and {@link #functionArgs()}, then {@link #evaluator()} compares either
 * played-vs-top or played-vs-literal when {@link #literalRight()} is present.
 *
 * @param prop          {@code color}, {@code rank}, or {@code effect} (effect uses class name)
 * @param function      e.g. {@link PropertyFunction#IDENTITY}, {@link PropertyFunction#REMAINDER}
 * @param functionArgs  positional parameters for the function (empty when none)
 * @param evaluator     default {@link PropertyEvaluator#EQUALS}
 * @param literalRight  when non-empty, right operand is this literal (coerced to match left type)
 *                      instead of the transformed top-of-discard value
 */
public record PropertyPayload(
    String prop,
    PropertyFunction function,
    List<Object> functionArgs,
    PropertyEvaluator evaluator,
    Optional<String> literalRight) {

  public PropertyPayload {
    prop = Objects.requireNonNull(prop, "prop").trim().toLowerCase(Locale.ROOT);
    function = Objects.requireNonNull(function, "function");
    evaluator = Objects.requireNonNull(evaluator, "evaluator");
    functionArgs = PropertyFunction.normalizeArgs(functionArgs);
    function.validateArgs(functionArgs);
    literalRight =
        literalRight != null
            ? literalRight.filter(s -> !s.isBlank()).map(s -> s.trim().toLowerCase(Locale.ROOT))
            : Optional.empty();
  }
}
