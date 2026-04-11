package oogasalad.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SplashScreenTest {

  private static final double TEST_WIDTH = 800;
  private static final double TEST_HEIGHT = 600;

  /** Index of the "pick a game" label in the splash {@link VBox} children. */
  private static final int PICK_LABEL_CHILD_INDEX = 4;

  /** Index of the game file {@link ListView} in the splash {@link VBox} children. */
  private static final int GAME_LIST_CHILD_INDEX = 5;

  /** Index of the start {@link Button} in the splash {@link VBox} children. */
  private static final int START_BUTTON_CHILD_INDEX = 6;

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  private static ResourceBundle englishBundle() {
    return ResourceBundle.getBundle("i18n.English");
  }

  @Test
  void buildScene_returnsSceneWithRequestedDimensions() {
    SplashScreen splash = new SplashScreen(englishBundle());
    Scene scene = splash.buildScene(s -> {}, b -> {}, p -> {}, 640, 480);
    assertEquals(640, scene.getWidth());
    assertEquals(480, scene.getHeight());
  }

  @Test
  void buildScene_rootVBoxHasSplashScreenStyleClass() {
    SplashScreen splash = new SplashScreen(englishBundle());
    Scene scene = splash.buildScene(s -> {}, b -> {}, p -> {}, TEST_WIDTH, TEST_HEIGHT);
    VBox root = (VBox) scene.getRoot();
    assertTrue(root.getStyleClass().contains("splash-screen"));
  }

  @Test
  void buildScene_pickGameLabelTextMatchesBundle() {
    SplashScreen splash = new SplashScreen(englishBundle());
    Scene scene = splash.buildScene(s -> {}, b -> {}, p -> {}, TEST_WIDTH, TEST_HEIGHT);
    VBox root = (VBox) scene.getRoot();
    Label pickLabel = (Label) root.getChildren().get(PICK_LABEL_CHILD_INDEX);
    assertEquals(englishBundle().getString("splash.pickGameLabel"), pickLabel.getText());
  }

  @Test
  void buildScene_nullOnGameSelected_throwsNullPointerException() {
    SplashScreen splash = new SplashScreen(englishBundle());
    assertThrows(NullPointerException.class,
        () -> splash.buildScene(null, b -> {}, p -> {}, 100, 100));
  }

  @Test
  void buildScene_nullOnLanguageChanged_throwsNullPointerException() {
    SplashScreen splash = new SplashScreen(englishBundle());
    assertThrows(NullPointerException.class,
        () -> splash.buildScene(s -> {}, null, p -> {}, 100, 100));
  }

  @Test
  void buildScene_nullOnAuthorGame_throwsNullPointerException() {
    SplashScreen splash = new SplashScreen(englishBundle());
    assertThrows(NullPointerException.class,
        () -> splash.buildScene(s -> {}, b -> {}, null, 100, 100));
  }

  @Test
  void buildScene_startButtonPassesResolvedJsonPathToCallback() {
    AtomicReference<String> path = new AtomicReference<>();
    SplashScreen splash = new SplashScreen(englishBundle());
    Scene scene = splash.buildScene(path::set, b -> {}, p -> {}, TEST_WIDTH, TEST_HEIGHT);
    VBox root = (VBox) scene.getRoot();
    Button start = (Button) root.getChildren().get(START_BUTTON_CHILD_INDEX);
    start.fire();
    assertNotNull(path.get());
    assertTrue(path.get().contains("data"), () -> "path was: " + path.get());
    assertTrue(path.get().endsWith(".json"), () -> "path was: " + path.get());
  }

  @Test
  void buildScene_whenGamesDirHasJsonFiles_listIsPopulated() {
    SplashScreen splash = new SplashScreen(englishBundle());
    Scene scene = splash.buildScene(s -> {}, b -> {}, p -> {}, TEST_WIDTH, TEST_HEIGHT);
    VBox root = (VBox) scene.getRoot();
    @SuppressWarnings("unchecked")
    ListView<String> gameList = (ListView<String>) root.getChildren().get(GAME_LIST_CHILD_INDEX);
    assertFalse(
        gameList.getItems().isEmpty(),
        "expected data/games/*.json when tests run from project root");
  }
}
