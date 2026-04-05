package oogasalad.model.uno.config;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import oogasalad.model.uno.action.PropertyEvaluator;
import oogasalad.model.uno.action.PropertyFunction;
import oogasalad.model.uno.action.PropertyPayload;

/**
 * JSON-friendly DTO for {@link PropertyPayload}. {@code function} defaults to identity; {@code
 * evaluator} to {@code ==}; {@code modDivisor} defaults to 2 when function is {@code %}.
 */
public record PropertyPayloadConfig(
    String prop,
    String function,
    String evaluator,
    Integer modDivisor,
    String literalRight) {

  public PropertyPayload toPayload() {
    String p =
        Objects.requireNonNull(prop, "prop").trim().toLowerCase(Locale.ROOT);
    PropertyFunction fn = parseFunction(function);
    PropertyEvaluator ev = parseEvaluator(evaluator);
    int div = 1;
    if (fn == PropertyFunction.REMAINDER) {
      div = modDivisor != null && modDivisor > 0 ? modDivisor : 2;
    }
    Optional<String> lit =
        literalRight == null || literalRight.isBlank()
            ? Optional.empty()
            : Optional.of(literalRight);
    return new PropertyPayload(p, fn, div, ev, lit);
  }

  private static PropertyFunction parseFunction(String raw) {
    if (raw == null || raw.isBlank()) {
      return PropertyFunction.IDENTITY;
    }
    return switch (raw.trim().toLowerCase(Locale.ROOT)) {
      case "identity", "itself", "id" -> PropertyFunction.IDENTITY;
      case "%", "remainder", "mod" -> PropertyFunction.REMAINDER;
      default -> throw new IllegalArgumentException("Unknown function: " + raw);
    };
  }

  private static PropertyEvaluator parseEvaluator(String raw) {
    if (raw == null || raw.isBlank()) {
      return PropertyEvaluator.EQUALS;
    }
    return switch (raw.trim()) {
      case "==", "eq", "equals" -> PropertyEvaluator.EQUALS;
      case ">=", "gte" -> PropertyEvaluator.GTE;
      case "<", "lt" -> PropertyEvaluator.LT;
      default -> throw new IllegalArgumentException("Unknown evaluator: " + raw);
    };
  }
}
