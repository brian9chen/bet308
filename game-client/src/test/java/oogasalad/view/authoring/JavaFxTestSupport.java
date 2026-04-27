package oogasalad.view.authoring;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import org.junit.jupiter.api.Assumptions;

/**
 * @author Lydia Jung
 */
final class JavaFxTestSupport {

  private JavaFxTestSupport() {}

  static void assumeJavaFxAvailable() {
    CompletableFuture<Boolean> startup = new CompletableFuture<>();
    Thread startupThread = new Thread(
        () -> {
          try {
            Platform.startup(() -> {});
            startup.complete(true);
          } catch (IllegalStateException alreadyStarted) {
            startup.complete(true);
          } catch (Throwable failure) {
            startup.complete(false);
          }
        },
        "javafx-test-startup");
    startupThread.setDaemon(true);
    startupThread.start();
    boolean ready = startup.completeOnTimeout(false, 4, TimeUnit.SECONDS).join();
    Assumptions.assumeTrue(ready, "Skipping: JavaFX toolkit unavailable in this environment");
  }
}
