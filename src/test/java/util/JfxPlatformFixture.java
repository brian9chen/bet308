package util;

import javafx.application.Platform;

/**
 * Starts the JavaFX toolkit once for plain JUnit tests that construct nodes or timelines without
 * TestFX's {@code ApplicationExtension}.
 */
public final class JfxPlatformFixture {

  private JfxPlatformFixture() {}

  /** Idempotent: safe to call from every test class's {@code @BeforeAll}. */
  public static void initToolkitIfNeeded() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started (e.g. by another test class or TestFX)
    }
  }
}
