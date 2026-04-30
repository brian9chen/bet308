package oogasalad.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Red tests for gameplay-driven multi-window support.
 */
class SceneManagerMultiWindowTest {

  private static final String BLACKJACK_PATH = "data/games/default/blackjack.json";

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }

  @AfterEach
  void closeStages() {
    runOnFxThread(
        () -> {
          for (Window window : new ArrayList<>(Window.getWindows())) {
            if (window instanceof Stage stage) {
              stage.close();
            } else {
              window.hide();
            }
          }
        });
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
  void gameplayOpenNewWindowButton_opensSecondSplashWindow_andKeepsOriginalGameplayScene() {
    runOnFxThread(
        () -> {
          Stage primaryStage = launchBlackjackWindow();

          requireButton(primaryStage, ".open-new-window-button").fire();

          List<Stage> showingStages = showingStages();
          assertEquals(2, showingStages.size());
          assertTrue(primaryStage.getScene().getRoot().getStyleClass().contains("game-view"));

          Stage spawnedStage = nonPrimaryStage(showingStages, primaryStage);
          assertTrue(!spawnedStage.getScene().getRoot().lookupAll(".splash-screen").isEmpty());
        });
  }

  @Test
  void spawnedSplashWindow_canLaunchDifferentGame_withoutReplacingOriginalGameplayWindow() {
    runOnFxThread(
        () -> {
          Stage primaryStage = launchBlackjackWindow();

          requireButton(primaryStage, ".open-new-window-button").fire();
          Stage spawnedStage = nonPrimaryStage(showingStages(), primaryStage);

          Button pokerTile =
              findButtonByText(
                  spawnedStage,
                  ResourceBundle.getBundle("i18n.English").getString("splash.tile.poker"));
          assertNotNull(pokerTile, "Expected spawned splash window to expose the Poker tile");
          pokerTile.fire();

          assertEquals("blackjack.json", primaryStage.getTitle());
          assertEquals("poker_real_ai_4_handed.json", spawnedStage.getTitle());
          assertTrue(primaryStage.getScene().getRoot().getStyleClass().contains("game-view"));
          assertTrue(spawnedStage.getScene().getRoot().getStyleClass().contains("game-view"));
        });
  }

  private static Stage launchBlackjackWindow() {
    Stage stage = new Stage();
    SceneManager manager = new SceneManager(stage);
    manager.showSplash();
    manager.showAuthoredGame(BLACKJACK_PATH);
    return stage;
  }

  private static ButtonBase requireButton(Stage stage, String selector) {
    Node button = stage.getScene().getRoot().lookup(selector);
    assertNotNull(button, "Expected to find control " + selector);
    return (ButtonBase) button;
  }

  private static Button findButtonByText(Stage stage, String text) {
    return stage.getScene().getRoot().lookupAll(".button").stream()
        .filter(Button.class::isInstance)
        .map(Button.class::cast)
        .filter(button -> text.equals(button.getText()))
        .findFirst()
        .orElse(null);
  }

  private static List<Stage> showingStages() {
    return Window.getWindows().stream()
        .filter(Window::isShowing)
        .filter(Stage.class::isInstance)
        .map(Stage.class::cast)
        .filter(stage -> stage.getScene() != null)
        .toList();
  }

  private static Stage nonPrimaryStage(List<Stage> stages, Stage primaryStage) {
    return stages.stream()
        .filter(stage -> stage != primaryStage)
        .findFirst()
        .orElseThrow();
  }
}
