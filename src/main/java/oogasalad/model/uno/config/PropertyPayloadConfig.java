package oogasalad.model.uno.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import oogasalad.model.uno.action.PropertyEvaluator;
import oogasalad.model.uno.action.PropertyFunction;
import oogasalad.model.uno.action.PropertyPayload;

/**
 * JSON-friendly DTO for {@link PropertyPayload}. {@code function} defaults to identity; {@code
 * evaluator} to {@code ==}. Positional {@code functionArgs} follow {@link PropertyFunction}. For
 * {@code REMAINDER} with no args, defaults to divisor {@code 2}.
 */
public record PropertyPayloadConfig(
    String prop,
    String function,
    String evaluator,
    List<Object> functionArgs,
    String literalRight) {

  public PropertyPayload toPayload() {
    String p =
        Objects.requireNonNull(prop, "prop").trim().toLowerCase(Locale.ROOT);
    PropertyFunction fn = parseFunction(function);
    PropertyEvaluator ev = parseEvaluator(evaluator);
    List<Object> args = new ArrayList<>();
    if (functionArgs != null) {
      args.addAll(functionArgs);
    }
    if (fn == PropertyFunction.REMAINDER && args.isEmpty()) {
      args.add(2);
    }
    Optional<String> lit =
        literalRight == null || literalRight.isBlank()
            ? Optional.empty()
            : Optional.of(literalRight);
    return new PropertyPayload(p, fn, args, ev, lit);
  }

  private static PropertyFunction parseFunction(String raw) {
    if (raw == null || raw.isBlank()) {
      return PropertyFunction.IDENTITY;
    }
    return switch (raw.trim().toLowerCase(Locale.ROOT)) {
      case "identity" -> PropertyFunction.IDENTITY;
      case "mod", "%" -> PropertyFunction.REMAINDER;
      case "min" -> PropertyFunction.MIN;
      default -> throw new IllegalArgumentException("Unknown function: " + raw);
    };
  }

  private static PropertyEvaluator parseEvaluator(String raw) {
    if (raw == null || raw.isBlank()) {
      return PropertyEvaluator.EQUALS;
    }
    return switch (raw.trim()) {
      case "==" -> PropertyEvaluator.EQUALS;
      case ">=" -> PropertyEvaluator.GTE;
      case "<" -> PropertyEvaluator.LT;
      default -> throw new IllegalArgumentException("Unknown evaluator: " + raw);
    };
  }
}
