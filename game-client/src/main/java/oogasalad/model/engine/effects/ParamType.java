package oogasalad.model.engine.effects;

/**
 * Describes the kind of value a {@link ParamSpec} expects. Used by the authoring UI to pick the
 * right input control (number spinner, text field, zone picker, expression builder, enum drop-down)
 * and by {@link CardEffectValidator} to type-check parameter values before they reach a handler.
 *
 * <p>{@link #VARIABLE_REF}, {@link #ZONE_REF}, and {@link #EXPRESSION} are textually strings, but
 * are distinguished so the UI can offer specialized editors (e.g. an autocompleting variable
 * picker vs. a free-form text field).
 */
public enum ParamType {
  /** Numeric value (Java {@code Number} or a numeric string). */
  NUMBER,
  /** Boolean value ({@code true}/{@code false}). */
  BOOLEAN,
  /** Free-form text. */
  TEXT,
  /** Name of a runtime variable (string). */
  VARIABLE_REF,
  /** Name of a zone (string). */
  ZONE_REF,
  /** An evaluator expression (string). */
  EXPRESSION,
  /** One value chosen from a fixed set listed in {@link ParamSpec#enumValues()}. */
  ENUM
}
