package oogasalad.model.authoring.macro;

import java.util.Objects;

/**
 * Identifies which macro the user picked from a tab-scoped menu, including the scope path needed
 * to resolve the classpath.
 *
 * @author Andrew Li
 */
public record MacroSelection(String scopePath, MacroIndexItem item) {

  public MacroSelection {
    Objects.requireNonNull(scopePath, "scopePath must not be null");
    Objects.requireNonNull(item, "item must not be null");
  }

  /** Classpath root resource path, e.g. {@code "/macros/phases/blackjack_setup_drawpile.json"}. */
  public String fullClasspath() {
    return "/" + scopePath + "/" + item.file();
  }
}
