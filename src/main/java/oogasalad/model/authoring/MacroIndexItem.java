package oogasalad.model.authoring;

import java.util.List;

/**
 * One macro entry from {@code macros/&lt;scope&gt;/index.json}, optionally with parameters for
 * template substitution.
 *
 * @param label menu label
 * @param file file name under the scope folder
 * @param parameters ordered parameter specs; empty for static macros
 */
public record MacroIndexItem(String label, String file, List<MacroParameterSpec> parameters) {

  public MacroIndexItem {
    parameters = parameters == null ? List.of() : List.copyOf(parameters);
  }

  /** Macro with no placeholders (classpath JSON is used as-is). */
  public static MacroIndexItem staticMacro(String label, String file) {
    return new MacroIndexItem(label, file, List.of());
  }
}
