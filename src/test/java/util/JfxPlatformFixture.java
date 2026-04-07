package util;

import javafx.application.Platform;

/**
 * Initializes the JavaFX toolkit for tests that do not use TestFX {@code ApplicationExtension}.
 *
 * author Lydia Jung
 */
public final class JfxPlatformFixture {

  private JfxPlatformFixture() {}

  public static void initToolkitIfNeeded() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }
}
