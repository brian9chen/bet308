package oogasalad.app;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SceneManagerTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }

  /** Runs {@code action} on the JavaFX application thread and waits for completion. */
  private static void runOnFxThread(Runnable action) {
    if (Platform.isFxApplicationThread()) {
      action.run();
      return;
    }
    CompletableFuture<Void> done = new CompletableFuture<>();
    Platform.runLater(
        () -> {
          try {
            action.run();
            done.complete(null);
          } catch (Throwable t) {
            done.completeExceptionally(t);
          }
        });
    done.join();
  }

  @Test
  void constructor_acceptsNonNullStage() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          new SceneManager(stage);
        });
  }

  @Test
  void constructor_rejectsNullStage() {
    assertThrows(NullPointerException.class, () -> new SceneManager(null));
  }

  @Test
  void showAuthoredGame_invalidDefinitionPath_wrapsIOException() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          SceneManager manager = new SceneManager(stage);
          assertThrows(
              RuntimeException.class,
              () -> manager.showAuthoredGame("data/games/does_not_exist_12345.json"));
        });
  }
}
