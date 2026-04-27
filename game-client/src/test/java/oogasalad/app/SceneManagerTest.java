package oogasalad.app;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import oogasalad.view.authoring.AuthoringView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Tests {@link SceneManager} construction and primary navigation paths.
 *
 * @author Lydia Jung
 */
class SceneManagerTest {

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
  void constructor_ValidStageOnFxThread_Constructs() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          new SceneManager(stage);
        });
  }

  @Test
  void constructor_NullStage_ThrowsNullPointer() {
    assertThrows(NullPointerException.class, () -> new SceneManager(null));
  }

  @Test
  void showAuthoredGame_MissingJsonPath_ThrowsRuntimeException() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          SceneManager manager = new SceneManager(stage);
          assertThrows(
              RuntimeException.class,
              () -> manager.showAuthoredGame("data/games/does_not_exist_12345.json"));
          stage.close();
        });
  }

  @Test
  void showTemplatePicker_Root_HasTemplatePickerScreenStyleClass() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          SceneManager manager = new SceneManager(stage);
          manager.showTemplatePicker();
          Scene scene = stage.getScene();
          VBox root = (VBox) scene.getRoot();
          assertTrue(root.getStyleClass().contains("template-picker-screen"));
          stage.close();
        });
  }

  @Test
  void showAuthoringFromTemplate_BlackjackJson_RootIsAuthoringView() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          SceneManager manager = new SceneManager(stage);
          manager.showAuthoringFromTemplate("data/games/default/blackjack.json");
          assertTrue(stage.getScene().getRoot() instanceof AuthoringView);
          AuthoringView view = (AuthoringView) stage.getScene().getRoot();
          assertTrue(view.getStyleClass().contains("authoring-root"));
          stage.close();
        });
  }

  @Test
  void showAuthoringFromTemplate_nullTemplate_opensBlankAuthoringView() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          SceneManager manager = new SceneManager(stage);
          manager.showAuthoringFromTemplate(null);
          assertTrue(stage.getScene().getRoot() instanceof AuthoringView);
          stage.close();
        });
  }

  @Test
  void showAuthoringFromTemplate_MissingFile_RootIsAuthoringView() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          SceneManager manager = new SceneManager(stage);
          manager.showAuthoringFromTemplate("data/games/does_not_exist_template_xyz.json");
          assertTrue(stage.getScene().getRoot() instanceof AuthoringView);
          stage.close();
        });
  }

  @Test
  void showAuthoredGameFromDefinition_nullDefinition_throwsNullPointer() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          SceneManager manager = new SceneManager(stage);
          assertThrows(
              NullPointerException.class,
              () -> manager.showAuthoredGameFromDefinition(null, null));
          stage.close();
        });
  }

  @Test
  void showAuthoring_nullPath_opensAuthoringView() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          SceneManager manager = new SceneManager(stage);
          manager.showAuthoring(null);
          assertTrue(stage.getScene().getRoot() instanceof AuthoringView);
          stage.close();
        });
  }

  @Test
  void showAuthoring_missingFile_throwsRuntimeException() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          SceneManager manager = new SceneManager(stage);
          var ex =
              assertThrows(
                  RuntimeException.class,
                  () -> manager.showAuthoring("data/games/___missing_game_xyz___.json"));
          assertTrue(ex.getMessage().contains("Failed to load game for editing"));
          stage.close();
        });
  }

  @Test
  void showAuthoringEntry_rootHasAuthoringEntryStyle() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          SceneManager manager = new SceneManager(stage);
          manager.showAuthoringEntry();
          assertTrue(
              ((VBox) stage.getScene().getRoot())
                  .getStyleClass()
                  .contains("authoring-entry-screen"));
          stage.close();
        });
  }

  @Test
  void showSplash_showsNodeWithSplashStyle() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          SceneManager manager = new SceneManager(stage);
          manager.showSplash();
          assertTrue(!stage.getScene().getRoot().lookupAll(".splash-screen").isEmpty());
          stage.close();
        });
  }

}
