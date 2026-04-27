package oogasalad.view.screens;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;
import oogasalad.util.GameFileProvider;
import oogasalad.view.screens.AuthoringEntryScreen;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class AuthoringEntryScreenTest {

  private static final double TEST_WIDTH = 800;
  private static final double TEST_HEIGHT = 600;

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

  @Test
  void buildScene_GivenWidthHeight_SceneSizeMatches() {
    AuthoringEntryScreen screen = new AuthoringEntryScreen(englishBundle());
    Scene scene = screen.buildScene(() -> {}, s -> {}, () -> {}, () -> {}, 640, 480);
    assertEquals(640, scene.getWidth());
    assertEquals(480, scene.getHeight());
  }

  @Test
  void buildScene_StandardLayout_RootVBoxHasScreenStyleClass() {
    AuthoringEntryScreen screen = new AuthoringEntryScreen(englishBundle());
    Scene scene =
        screen.buildScene(() -> {}, s -> {}, () -> {}, () -> {}, TEST_WIDTH, TEST_HEIGHT);
    VBox root = (VBox) scene.getRoot();
    assertTrue(root.getStyleClass().contains("authoring-entry-screen"));
  }

  @Test
  void buildScene_NullOnCreate_ThrowsNullPointer() {
    AuthoringEntryScreen screen = new AuthoringEntryScreen(englishBundle());
    assertThrows(
        NullPointerException.class,
        () -> screen.buildScene(null, s -> {}, () -> {}, () -> {}, 100, 100));
  }

  @Test
  void buildScene_NullOnEdit_ThrowsNullPointer() {
    AuthoringEntryScreen screen = new AuthoringEntryScreen(englishBundle());
    assertThrows(
        NullPointerException.class,
        () -> screen.buildScene(() -> {}, null, () -> {}, () -> {}, 100, 100));
  }

  @Test
  void buildScene_NullOnLlm_ThrowsNullPointer() {
    AuthoringEntryScreen screen = new AuthoringEntryScreen(englishBundle());
    assertThrows(
        NullPointerException.class,
        () -> screen.buildScene(() -> {}, s -> {}, null, () -> {}, 100, 100));
  }

  @Test
  void buildScene_NullOnBack_ThrowsNullPointer() {
    AuthoringEntryScreen screen = new AuthoringEntryScreen(englishBundle());
    assertThrows(
        NullPointerException.class,
        () -> screen.buildScene(() -> {}, s -> {}, () -> {}, null, 100, 100));
  }

  @Test
  void buildScene_FireCreateButton_InvokesOnCreate() {
    AtomicBoolean fired = new AtomicBoolean(false);
    AuthoringEntryScreen screen = new AuthoringEntryScreen(englishBundle());
    Scene scene = screen.buildScene(
        () -> fired.set(true), s -> {}, () -> {}, () -> {}, TEST_WIDTH, TEST_HEIGHT);
    VBox root = (VBox) scene.getRoot();
    Button create = (Button) root.getChildren().get(2);
    create.fire();
    assertTrue(fired.get());
  }

  @Test
  void buildScene_FireLlmButton_InvokesLlmHandler() {
    AtomicBoolean fired = new AtomicBoolean(false);
    AuthoringEntryScreen screen = new AuthoringEntryScreen(englishBundle());
    Scene scene = screen.buildScene(
        () -> {}, s -> {}, () -> fired.set(true), () -> {}, TEST_WIDTH, TEST_HEIGHT);
    VBox root = (VBox) scene.getRoot();
    Button llm = (Button) root.getChildren().get(3);
    llm.fire();
    assertTrue(fired.get());
  }

  @Test
  void buildScene_EditWithBlackjackSelected_ResolvesJsonPath() {
    AtomicReference<String> path = new AtomicReference<>();
    AuthoringEntryScreen screen = new AuthoringEntryScreen(englishBundle());
    Scene scene =
        screen.buildScene(() -> {}, path::set, () -> {}, () -> {}, TEST_WIDTH, TEST_HEIGHT);
    VBox root = (VBox) scene.getRoot();
    @SuppressWarnings("unchecked")
    ListView<String> list = (ListView<String>) root.getChildren().get(5);
    List<String> items = list.getItems();
    int idx =
        IntStream.range(0, items.size())
            .filter(i -> items.get(i).replace('\\', '/').equals("default/blackjack.json"))
            .findFirst()
            .orElse(-1);
    assertTrue(idx >= 0, "expected default/blackjack.json in game list");
    list.getSelectionModel().select(idx);
    Button edit = (Button) root.getChildren().get(6);
    edit.fire();
    assertTrue(path.get().replace('\\', '/').endsWith("data/games/default/blackjack.json"));
  }

  @Test
  void buildScene_FireBackButton_InvokesOnBack() {
    AtomicBoolean fired = new AtomicBoolean(false);
    AuthoringEntryScreen screen = new AuthoringEntryScreen(englishBundle());
    Scene scene = screen.buildScene(
        () -> {}, s -> {}, () -> {}, () -> fired.set(true), TEST_WIDTH, TEST_HEIGHT);
    VBox root = (VBox) scene.getRoot();
    Button back = (Button) root.getChildren().get(7);
    back.fire();
    assertTrue(fired.get());
  }
}
