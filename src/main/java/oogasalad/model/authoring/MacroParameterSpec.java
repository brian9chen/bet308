package oogasalad.model.authoring;

/**
 * One placeholder in a parameterized macro template (e.g. {@code ${deck}} maps to key {@code
 * deck}).
 *
 * @param key placeholder name without braces; must match keys in the template
 * @param type how values are chosen and validated
 * @param label short label for the dialog
 * @param defaultValue optional default (may be null); used to pre-select or pre-fill
 */
public record MacroParameterSpec(
    String key, MacroParameterType type, String label, String defaultValue) {}
