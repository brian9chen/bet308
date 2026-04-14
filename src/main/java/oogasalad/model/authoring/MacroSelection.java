package oogasalad.model.authoring;

/**
 * Identifies which macro the user picked from a tab-scoped menu, including the scope path needed
 * to resolve the classpath.
 */
public record MacroSelection(String scopePath, MacroIndexItem item) {

  /** Classpath root resource path, e.g. {@code "/macros/phases/blackjack_setup_drawpile.json"}. */
  public String fullClasspath() {
    return "/" + scopePath + "/" + item.file();
  }
}
