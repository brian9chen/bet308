package oogasalad.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.DialogPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Tests window scene helper behavior.
 *
 * @author Lydia Jung
 */
class WindowSceneCoordinatorTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }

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
  void primarySceneDimensions_WhenNotShowing_UseDefaults() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          WindowSceneCoordinator coordinator =
              new WindowSceneCoordinator(stage, 1280, 960, 960, 720);
          assertEquals(1280, coordinator.primarySceneWidthForNavigation());
          assertEquals(960, coordinator.primarySceneHeightForNavigation());
          stage.close();
        });
  }

  @Test
  void setPrimaryScene_AssignsScene() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          WindowSceneCoordinator coordinator =
              new WindowSceneCoordinator(stage, 1280, 960, 960, 720);
          Scene scene = new Scene(new VBox());
          coordinator.setPrimaryScene(scene);
          assertEquals(scene, stage.getScene());
          stage.close();
        });
  }

  @Test
  void applyDialogCss_CopiesStageStylesheet() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          Scene scene = new Scene(new VBox());
          scene.getStylesheets().add("app.css");
          stage.setScene(scene);
          WindowSceneCoordinator coordinator =
              new WindowSceneCoordinator(stage, 1280, 960, 960, 720);
          DialogPane pane = new DialogPane();
          coordinator.applyDialogCss(pane);
          assertTrue(pane.getStylesheets().contains("app.css"));
          stage.close();
        });
  }
}
