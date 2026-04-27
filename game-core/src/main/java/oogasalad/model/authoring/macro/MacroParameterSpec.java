package oogasalad.model.authoring.macro;

import java.util.List;
import java.util.Objects;

/**
 * One placeholder in a parameterized macro template (e.g. {@code ${deck}} maps to key {@code
 * deck}).
 *
 * @param key placeholder name without braces; must be alphanumeric/underscore
 * @param type how values are chosen and validated
 * @param label short label for the dialog
 * @param defaultValue optional default (may be null); used to pre-select or pre-fill
 * @param options for {@link MacroParameterType#CHOICE}, the allowed values (from {@code
 *     index.json} {@code options} array); empty for other types
 *
 * @author Andrew Li
 */
public record MacroParameterSpec(
    String key, MacroParameterType type, String label, String defaultValue, List<String> options) {

  public MacroParameterSpec {
    Objects.requireNonNull(key, "key must not be null");
    Objects.requireNonNull(type, "type must not be null");
    Objects.requireNonNull(label, "label must not be null");
    if (key.isBlank()) {
      throw new IllegalArgumentException("key must not be blank");
    }
    options = options == null ? List.of() : List.copyOf(options);
  }
}
