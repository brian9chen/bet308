package oogasalad.model.engine.effects;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.authoring.CardEffect.EffectDescriptor;

/**
 * Validates an authored {@link EffectDescriptor} against the {@link ParamSpec}s declared by its
 * handler. Used by:
 *
 * <ul>
 *   <li>{@link CardEffectEngine}, which calls {@link #validate(EffectDescriptor)} before
 *       dispatching, so handlers see only well-formed parameter maps.
 *   <li>The authoring UI ({@code CardEffectsPanel}), which calls {@link #errors(EffectDescriptor)}
 *       to show inline messages without throwing.
 * </ul>
 */
public final class CardEffectValidator {

  private final CardEffectRegistry registry;

  public CardEffectValidator(CardEffectRegistry registry) {
    this.registry = Objects.requireNonNull(registry, "registry");
  }

  /**
   * Validates the descriptor and throws on the first violation.
   *
   * @throws IllegalArgumentException when the type is unregistered or any param is missing/wrong
   */
  public void validate(EffectDescriptor descriptor) {
    List<String> errors = errors(descriptor);
    if (!errors.isEmpty()) {
      throw new IllegalArgumentException(
          "Invalid card effect '" + descriptor.type() + "': " + String.join("; ", errors));
    }
  }

  /**
   * Returns all validation error messages for the descriptor, or an empty list when valid. Never
   * throws — designed for UI use where multiple errors should be reported at once.
   */
  public List<String> errors(EffectDescriptor descriptor) {
    List<String> errors = new ArrayList<>();
    if (descriptor == null) {
      errors.add("descriptor is null");
      return errors;
    }
    if (!registry.contains(descriptor.type())) {
      errors.add("unknown effect type '" + descriptor.type() + "'");
      return errors;
    }
    CardEffectTypeDescriptor desc = registry.require(descriptor.type()).describe();
    Map<String, Object> params = descriptor.params() == null ? Map.of() : descriptor.params();
    for (ParamSpec spec : desc.params()) {
      Object value = params.get(spec.name());
      if (value == null) {
        if (spec.required()) {
          errors.add("missing required parameter '" + spec.name() + "'");
        }
        continue;
      }
      if (!typeMatches(value, spec.type())) {
        errors.add("parameter '" + spec.name() + "' has wrong type: expected "
            + spec.type() + ", got " + value.getClass().getSimpleName());
        continue;
      }
      if (spec.type() == ParamType.ENUM && !spec.enumValues().contains(String.valueOf(value))) {
        errors.add("parameter '" + spec.name() + "' must be one of "
            + spec.enumValues() + " but was '" + value + "'");
      }
    }
    return errors;
  }

  private static boolean typeMatches(Object value, ParamType type) {
    return switch (type) {
      case NUMBER -> value instanceof Number || (value instanceof String s && isNumeric(s));
      case BOOLEAN -> value instanceof Boolean
          || (value instanceof String s && isBoolean(s));
      case TEXT, VARIABLE_REF, ZONE_REF, EXPRESSION, ENUM -> value instanceof String;
    };
  }

  private static boolean isNumeric(String s) {
    if (s == null || s.isBlank()) {
      return false;
    }
    try {
      Double.parseDouble(s.trim());
      return true;
    } catch (NumberFormatException e) {
      return false;
    }
  }

  private static boolean isBoolean(String s) {
    return "true".equalsIgnoreCase(s) || "false".equalsIgnoreCase(s);
  }
}
