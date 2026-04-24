package oogasalad.model.engine.effects;

import java.util.List;
import java.util.Objects;

/**
 * Describes a single parameter accepted by a {@link CardEffectHandler}. Used for two purposes:
 *
 * <ul>
 *   <li>The authoring UI ({@code CardEffectsPanel}) reads {@link #type()}, {@link #defaultValue()},
 *       {@link #description()}, and {@link #enumValues()} to render the right input control.
 *   <li>{@link CardEffectValidator} reads {@link #required()}, {@link #type()}, and {@link
 *       #enumValues()} to validate authored parameter values before a handler executes.
 * </ul>
 *
 * @param name machine identifier of the parameter (used as the JSON key)
 * @param type how the value should be interpreted
 * @param defaultValue UI form pre-fill value when the author has not yet supplied one. May be
 *     {@code null}. <b>Not</b> used as a runtime fallback by {@link CardEffectValidator}: a
 *     {@code required} parameter must still be present in the descriptor's params map even if a
 *     default is declared. Handlers that want a runtime fallback should use
 *     {@code CardEffectContext.intParam}/{@code stringParam}/{@code booleanParam} which take their
 *     own default arguments.
 * @param required when true, the validator reports an error if the descriptor's params map does
 *     not contain a non-null value for this parameter
 * @param description short human-readable description for tooltips/help text
 * @param enumValues allowed string values when {@code type == ENUM}; empty for other types
 */
public record ParamSpec(
    String name,
    ParamType type,
    Object defaultValue,
    boolean required,
    String description,
    List<String> enumValues
) {

  public ParamSpec {
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(type, "type");
    description = description == null ? "" : description;
    enumValues = enumValues == null ? List.of() : List.copyOf(enumValues);
    if (type == ParamType.ENUM && enumValues.isEmpty()) {
      throw new IllegalArgumentException(
          "ENUM ParamSpec '" + name + "' must declare at least one enumValue");
    }
  }

  /** Convenience: optional parameter with no description and no enum values. */
  public static ParamSpec optional(String name, ParamType type, Object defaultValue) {
    return new ParamSpec(name, type, defaultValue, false, "", List.of());
  }

  /** Convenience: optional parameter with a description. */
  public static ParamSpec optional(
      String name, ParamType type, Object defaultValue, String description) {
    return new ParamSpec(name, type, defaultValue, false, description, List.of());
  }

  /** Convenience: required parameter with a description. */
  public static ParamSpec required(
      String name, ParamType type, Object defaultValue, String description) {
    return new ParamSpec(name, type, defaultValue, true, description, List.of());
  }
}
