package oogasalad.model.authoring.macro;

import java.util.List;
import java.util.Objects;

/**
 * One macro entry from {@code macros/&lt;scope&gt;/index.json}, optionally with parameters for
 * template substitution.
 *
 * @param label menu label (non-null, non-blank)
 * @param file file name under the scope folder (non-null, non-blank)
 * @param game optional game/category tag for grouping in menus (nullable)
 * @param parameters ordered parameter specs; empty for static macros
 *
 * @author Andrew Li
 */
public record MacroIndexItem(
    String label, String file, String game, List<MacroParameterSpec> parameters) {

  public MacroIndexItem {
    Objects.requireNonNull(label, "label must not be null");
    Objects.requireNonNull(file, "file must not be null");
    if (label.isBlank() || file.isBlank()) {
      throw new IllegalArgumentException("label and file must not be blank");
    }
    parameters = parameters == null ? List.of() : List.copyOf(parameters);
  }
}
