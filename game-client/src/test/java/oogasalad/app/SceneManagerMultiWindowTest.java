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
import javafx.scene.control.ComboBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Exercises splash-driven multi-window support. */
class SceneManagerMultiWindowTest {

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
  void splashOpenNewWindowButton_opensSecondSplashWindow_andKeepsOriginalSplashScene() {
    runOnFxThread(
        () -> {
          Stage primaryStage = launchSplashWindow();

          requireButton(primaryStage, ".open-new-window-button").fire();

          List<Stage> showingStages = showingStages();
          assertEquals(2, showingStages.size());
          assertTrue(!primaryStage.getScene().getRoot().lookupAll(".splash-screen").isEmpty());

          Stage spawnedStage = nonPrimaryStage(showingStages, primaryStage);
          assertTrue(!spawnedStage.getScene().getRoot().lookupAll(".splash-screen").isEmpty());
        });
  }

  @Test
  void spawnedSplashWindow_canLaunchDifferentGame_withoutReplacingOriginalGameplayWindow() {
    runOnFxThread(
        () -> {
          Stage primaryStage = launchSplashWindow();

          requireButton(primaryStage, ".open-new-window-button").fire();
          Stage spawnedStage = nonPrimaryStage(showingStages(), primaryStage);

          Button blackjackTile =
              findButtonByText(
                  primaryStage,
                  ResourceBundle.getBundle("i18n.English").getString("splash.tile.blackjack"));
          Button pokerTile =
              findButtonByText(
                  spawnedStage,
                  ResourceBundle.getBundle("i18n.English").getString("splash.tile.poker"));
          assertNotNull(blackjackTile, "Expected primary splash window to expose the Blackjack tile");
          assertNotNull(pokerTile, "Expected spawned splash window to expose the Poker tile");
          blackjackTile.fire();
          pokerTile.fire();

          assertEquals("blackjack.json", primaryStage.getTitle());
          assertEquals("poker_real_ai_4_handed.json", spawnedStage.getTitle());
          assertTrue(primaryStage.getScene().getRoot().getStyleClass().contains("game-view"));
          assertTrue(spawnedStage.getScene().getRoot().getStyleClass().contains("game-view"));
        });
  }

  @Test
  void splashThemeSelection_carriesIntoNewWindow() {
    runOnFxThread(
        () -> {
          Stage primaryStage = launchSplashWindow();
          @SuppressWarnings("unchecked")
          ComboBox<Object> themeSelector =
              (ComboBox<Object>) requireNode(primaryStage, ".theme-selector");
          assertTrue(themeSelector.getItems().size() >= 2);

          List<String> originalStylesheets = List.copyOf(primaryStage.getScene().getStylesheets());
          themeSelector.getSelectionModel().selectLast();
          List<String> selectedThemeStylesheets =
              List.copyOf(primaryStage.getScene().getStylesheets());
          assertTrue(!selectedThemeStylesheets.equals(originalStylesheets));

          requireButton(primaryStage, ".open-new-window-button").fire();
          Stage spawnedStage = nonPrimaryStage(showingStages(), primaryStage);

          assertEquals(selectedThemeStylesheets, spawnedStage.getScene().getStylesheets());
        });
  }

  private static Stage launchSplashWindow() {
    Stage stage = new Stage();
    SceneManager manager = new SceneManager(stage);
    manager.showSplash();
    return stage;
  }

  private static ButtonBase requireButton(Stage stage, String selector) {
    return (ButtonBase) requireNode(stage, selector);
  }

  private static Node requireNode(Stage stage, String selector) {
    Node node = stage.getScene().getRoot().lookup(selector);
    assertNotNull(node, "Expected to find control " + selector);
    return node;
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
