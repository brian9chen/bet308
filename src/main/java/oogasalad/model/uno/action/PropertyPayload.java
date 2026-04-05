package oogasalad.model.uno.action;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * One atomic check: read {@code prop} from played and top card, optionally transform with
 * {@link #function()}, then {@link #evaluator()} compares either played-vs-top or played-vs-literal
 * when {@link #literalRight()} is present.
 *
 * @param prop         {@code color}, {@code rank}, or {@code effect} (effect uses class name)
 * @param function     default {@link PropertyFunction#IDENTITY}; use {@link PropertyFunction#REMAINDER}
 *                     for parity ({@code modDivisor} e.g. 2)
 * @param modDivisor   used only when {@code function == REMAINDER}; otherwise ignored (use 1)
 * @param evaluator    default {@link PropertyEvaluator#EQUALS}
 * @param literalRight when non-empty, right operand is this literal (coerced to match left type)
 *                     instead of the transformed top-of-discard value
 */
public record PropertyPayload(
    String prop,
    PropertyFunction function,
    int modDivisor,
    PropertyEvaluator evaluator,
    Optional<String> literalRight) {

  public PropertyPayload {
    prop = Objects.requireNonNull(prop, "prop").trim().toLowerCase(Locale.ROOT);
    function = Objects.requireNonNull(function, "function");
    evaluator = Objects.requireNonNull(evaluator, "evaluator");
    if (function == PropertyFunction.REMAINDER && modDivisor <= 0) {
      throw new IllegalArgumentException("REMAINDER requires modDivisor > 0");
    }
    if (function == PropertyFunction.IDENTITY) {
      modDivisor = 1;
    }
    literalRight =
        literalRight != null
            ? literalRight.filter(s -> !s.isBlank()).map(s -> s.trim().toLowerCase(Locale.ROOT))
            : Optional.empty();
  }
}
