package oogasalad.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SceneThemeTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }

  private static void runOnFx(Runnable r) {
    if (Platform.isFxApplicationThread()) {
      r.run();
      return;
    }
    CompletableFuture<Void> done = new CompletableFuture<>();
    Platform.runLater(
        () -> {
          try {
            r.run();
            done.complete(null);
          } catch (Throwable t) {
            done.completeExceptionally(t);
          }
        });
    done.join();
  }

  @Test
  void applyGameStylesheet_NewScene_SetsAppFillAndAppliesGameStylesheet() {
    runOnFx(
        () -> {
          Scene scene = new Scene(new StackPane(), 80, 60);
          SceneTheme.applyGameStylesheet(scene);
          assertEquals(SceneTheme.APP_SCENE_FILL, scene.getFill());
          assertFalse(scene.getStylesheets().isEmpty());
        });
  }

  @Test
  void applyGameStylesheet_Reapplied_DoesNotDuplicateThemeStylesheet() {
    runOnFx(
        () -> {
          Scene scene = new Scene(new StackPane(), 80, 60);
          SceneTheme.applyGameStylesheet(scene);
          SceneTheme.applyGameStylesheet(scene);
          long distinctStylesheets = scene.getStylesheets().stream().distinct().count();
          assertEquals(distinctStylesheets, scene.getStylesheets().size());
        });
  }
}
