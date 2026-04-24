package oogasalad.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.ResourceBundle;
import oogasalad.util.GameFileProvider;
import oogasalad.util.ResourcePaths;
import oogasalad.view.screens.SplashScreen;
import oogasalad.view.screens.SplashScreen.DataGamePickerRow;
import javafx.scene.control.ComboBox;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SplashScreenTest {

  private static final double TEST_WIDTH = 800;
  private static final double TEST_HEIGHT = 600;

  private static BorderPane splashBorderPane(Scene scene) {
    javafx.scene.Node root = scene.getRoot();
    if (root instanceof StackPane sp && !sp.getChildren().isEmpty()) {
      javafx.scene.Node inner = sp.getChildren().getFirst();
      if (inner instanceof BorderPane bp) {
        return bp;
      }
    }
    return (BorderPane) root;
  }

  private static GridPane splashGameGrid(Scene scene) {
    BorderPane root = splashBorderPane(scene);
    HBox bottom = (HBox) root.getBottom();
    VBox stack = (VBox) bottom.getChildren().getFirst();
    return (GridPane) stack.getChildren().getLast();
  }

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }

  private static ResourceBundle englishBundle() {
    return ResourceBundle.getBundle("i18n.English");
  }

  private static List<GameFileProvider.PlayableDefault> defaultGames() {
    return new GameFileProvider().getDefaultPlayableGames();
  }

  private static Scene buildDefaultScene() {
    SplashScreen splash = new SplashScreen(englishBundle());
    return splash.buildScene(
        s -> {},
        b -> {},
        () -> {},
        defaultGames(),
        List.of(),
        TEST_WIDTH,
        TEST_HEIGHT);
  }

  @Test
  void buildScene_returnsSceneWithRequestedDimensions() {
    SplashScreen splash = new SplashScreen(englishBundle());
    Scene scene =
        splash.buildScene(s -> {}, b -> {}, () -> {}, defaultGames(), List.of(), 640, 480);
    assertEquals(640, scene.getWidth());
    assertEquals(480, scene.getHeight());
  }

  @Test
  void buildScene_rootHasSplashScreenStyleClass() {
    Scene scene = buildDefaultScene();
    BorderPane inner = splashBorderPane(scene);
    assertTrue(inner.getStyleClass().contains("splash-screen"));
  }

  @Test
  void buildScene_topRegionIsLanguageBarWithoutAccountStrip() {
    Scene scene = buildDefaultScene();
    BorderPane inner = splashBorderPane(scene);
    javafx.scene.Node top = inner.getTop();
    assertTrue(top instanceof HBox);
    HBox topRow = (HBox) top;
    assertTrue(topRow.getStyleClass().contains("splash-language-bar"));
    assertTrue(
        topRow.getChildren().stream().noneMatch(n -> n.getStyleClass().contains("splash-account-bar")));
  }

  @Test
  void buildScene_nullOnGameSelected_throwsNullPointerException() {
    SplashScreen splash = new SplashScreen(englishBundle());
    assertThrows(
        NullPointerException.class,
        () -> splash.buildScene(null, b -> {}, () -> {}, defaultGames(), List.of(), 100, 100));
  }

  @Test
  void buildScene_nullOnLanguageChanged_throwsNullPointerException() {
    SplashScreen splash = new SplashScreen(englishBundle());
    assertThrows(
        NullPointerException.class,
        () -> splash.buildScene(s -> {}, null, () -> {}, defaultGames(), List.of(), 100, 100));
  }

  @Test
  void buildScene_nullTransitionToAuthoring_throwsNullPointerException() {
    SplashScreen splash = new SplashScreen(englishBundle());
    assertThrows(
        NullPointerException.class,
        () -> splash.buildScene(s -> {}, b -> {}, null, defaultGames(), List.of(), 100, 100));
  }

  @Test
  void buildScene_nullDefaultPlayableGames_throwsNullPointerException() {
    SplashScreen splash = new SplashScreen(englishBundle());
    assertThrows(
        NullPointerException.class,
        () -> splash.buildScene(s -> {}, b -> {}, () -> {}, null, List.of(), 100, 100));
  }

  @Test
  void buildScene_nullDataGamesRelative_throwsNullPointerException() {
    SplashScreen splash = new SplashScreen(englishBundle());
    assertThrows(
        NullPointerException.class,
        () -> splash.buildScene(s -> {}, b -> {}, () -> {}, defaultGames(), null, 100, 100));
  }

  @Test
  void firstGameTile_invokesCallbackWithBlackjackPath() {
    AtomicReference<String> path = new AtomicReference<>();
    SplashScreen splash = new SplashScreen(englishBundle());
    Scene scene = splash.buildScene(
        path::set, b -> {}, () -> {}, defaultGames(), List.of(), TEST_WIDTH, TEST_HEIGHT);
    GridPane grid = splashGameGrid(scene);
    Button firstTile = (Button) grid.getChildren().getFirst();
    firstTile.fire();
    Path expected =
        ResourcePaths.resolveDataPrefixPath("data/games/default/blackjack.json").normalize();
    assertEquals(expected, Path.of(path.get()).normalize());
  }

  @Test
  void authoringTile_invokesTransitionHandler() {
    AtomicBoolean fired = new AtomicBoolean(false);
    SplashScreen splash = new SplashScreen(englishBundle());
    Scene scene = splash.buildScene(
        s -> {}, b -> {}, () -> fired.set(true), defaultGames(), List.of(), TEST_WIDTH, TEST_HEIGHT);
    GridPane grid = splashGameGrid(scene);
    Button authoring = (Button) grid.getChildren().getLast();
    authoring.fire();
    assertTrue(fired.get());
  }

  @Test
  void playFromDataPicker_invokesCallbackWithResolvedPath() {
    AtomicReference<String> path = new AtomicReference<>();
    SplashScreen splash = new SplashScreen(englishBundle());
    Scene scene = splash.buildScene(
        path::set,
        b -> {},
        () -> {},
        defaultGames(),
        List.of("default/blackjack.json"),
        TEST_WIDTH,
        TEST_HEIGHT);
    BorderPane root = splashBorderPane(scene);
    HBox bottom = (HBox) root.getBottom();
    VBox stack = (VBox) bottom.getChildren().getFirst();
    HBox dataRow = (HBox) stack.getChildren().getFirst();
    @SuppressWarnings("unchecked")
    ComboBox<DataGamePickerRow> combo =
        (ComboBox<DataGamePickerRow>) dataRow.getChildren().get(1);
    Button play = (Button) dataRow.getChildren().get(2);
    combo.getItems().stream()
        .filter(r -> !r.sectionHeader() && "default/blackjack.json".equals(r.relativePath()))
        .findFirst()
        .ifPresent(combo::setValue);
    play.fire();
    Path expected =
        ResourcePaths.resolveDataPrefixPath("data/games/default/blackjack.json").normalize();
    assertEquals(expected, Path.of(path.get()).normalize());
  }

  @Test
  void buildScene_withSignedInChipBalance_showsChipsInTopBar() {
    SplashScreen splash = new SplashScreen(englishBundle());
    Scene scene =
        splash.buildScene(
            s -> {},
            b -> {},
            () -> {},
            defaultGames(),
            List.of(),
            null,
            null,
            null,
            () -> {},
            "fox",
            7L,
            TEST_WIDTH,
            TEST_HEIGHT);
    BorderPane inner = splashBorderPane(scene);
    HBox topRow = (HBox) inner.getTop();
    long chipLabels =
        topRow.getChildren().stream()
            .filter(
                n ->
                    n instanceof Label l
                        && l.getStyleClass().contains("splash-chip-balance"))
            .count();
    assertEquals(1, chipLabels);
    Label chip =
        (Label)
            topRow.getChildren().stream()
                .filter(
                    n ->
                        n instanceof Label l
                            && l.getStyleClass().contains("splash-chip-balance"))
                .findFirst()
                .orElseThrow();
    String expected = englishBundle().getString("splash.chipsPrefix") + ": 7";
    assertEquals(expected, chip.getText());
  }

  @Test
  void buildScene_withOnOpenProfile_wrapsSplashInStackPaneWithFab() {
    AtomicBoolean profileOpened = new AtomicBoolean(false);
    SplashScreen splash = new SplashScreen(englishBundle());
    Scene scene =
        splash.buildScene(
            s -> {},
            b -> {},
            () -> {},
            defaultGames(),
            List.of(),
            null,
            null,
            null,
            () -> profileOpened.set(true),
            "fox",
            null,
            TEST_WIDTH,
            TEST_HEIGHT);
    assertTrue(scene.getRoot() instanceof StackPane);
    StackPane stack = (StackPane) scene.getRoot();
    assertTrue(stack.getChildren().size() >= 2);
    Button fab = (Button) stack.getChildren().getLast();
    fab.fire();
    assertTrue(profileOpened.get());
  }
}
