package oogasalad.view.screens;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TemplatePickerScreenTest {

  private static final double TEST_WIDTH = 800;
  private static final double TEST_HEIGHT = 600;

  /** Root VBox: topBar, title, subtitle, template grid. */
  private static final int GRID_CHILD_INDEX = 3;

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  @Test
  void getTemplates_StaticList_SixIdsInOrderWithCustomLast() {
    List<TemplatePickerScreen.TemplateInfo> templates = TemplatePickerScreen.getTemplates();
    assertEquals(6, templates.size());
    assertEquals("blackjack", templates.get(0).id());
    assertEquals("poker", templates.get(1).id());
    assertEquals("uno", templates.get(2).id());
    assertEquals("war", templates.get(3).id());
    assertEquals("gofish", templates.get(4).id());
    assertEquals("custom", templates.get(5).id());
    assertEquals("data/games/default/blackjack.json", templates.get(0).jsonPath());
    assertEquals(null, templates.get(5).jsonPath());
  }

  @Test
  void buildScene_GivenSize_SceneWidthHeightMatch() {
    TemplatePickerScreen picker = new TemplatePickerScreen();
    Scene scene = picker.buildScene(s -> {}, () -> {}, 640, 480);
    assertEquals(640, scene.getWidth());
    assertEquals(480, scene.getHeight());
  }

  @Test
  void buildScene_Root_VBoxWithTemplatePickerStyle() {
    TemplatePickerScreen picker = new TemplatePickerScreen();
    Scene scene = picker.buildScene(s -> {}, () -> {}, TEST_WIDTH, TEST_HEIGHT);
    VBox root = (VBox) scene.getRoot();
    assertTrue(root.getStyleClass().contains("template-picker-screen"));
  }

  @Test
  void buildScene_TopBar_FirstControlIsBackButton() {
    TemplatePickerScreen picker = new TemplatePickerScreen();
    Scene scene = picker.buildScene(s -> {}, () -> {}, TEST_WIDTH, TEST_HEIGHT);
    VBox root = (VBox) scene.getRoot();
    HBox topBar = (HBox) root.getChildren().getFirst();
    assertTrue(topBar.getChildren().getFirst() instanceof javafx.scene.control.Button);
  }

  @Test
  void buildScene_Grid_TileCountEqualsTemplateList() {
    TemplatePickerScreen picker = new TemplatePickerScreen();
    Scene scene = picker.buildScene(s -> {}, () -> {}, TEST_WIDTH, TEST_HEIGHT);
    VBox root = (VBox) scene.getRoot();
    FlowPane grid = (FlowPane) root.getChildren().get(GRID_CHILD_INDEX);
    assertEquals(TemplatePickerScreen.getTemplates().size(), grid.getChildren().size());
  }

  @Test
  void buildScene_NullOnSelect_ThrowsNullPointer() {
    TemplatePickerScreen picker = new TemplatePickerScreen();
    assertThrows(NullPointerException.class,
        () -> picker.buildScene(null, () -> {}, 100, 100));
  }

  @Test
  void buildScene_NullOnBack_ThrowsNullPointer() {
    TemplatePickerScreen picker = new TemplatePickerScreen();
    assertThrows(NullPointerException.class,
        () -> picker.buildScene(s -> {}, null, 100, 100));
  }

  @Test
  void buildScene_ClickFirstCard_InvokesWithBlackjackJson() {
    AtomicReference<String> selected = new AtomicReference<>();
    TemplatePickerScreen picker = new TemplatePickerScreen();
    Scene scene = picker.buildScene(selected::set, () -> {}, TEST_WIDTH, TEST_HEIGHT);
    VBox root = (VBox) scene.getRoot();
    FlowPane grid = (FlowPane) root.getChildren().get(GRID_CHILD_INDEX);
    VBox firstCard = (VBox) grid.getChildren().getFirst();

    MouseEvent click = new MouseEvent(
        MouseEvent.MOUSE_CLICKED,
        0, 0, 0, 0,
        MouseButton.PRIMARY,
        1,
        false, false, false, false,
        true, false, false,
        false, false, false,
        null);
    firstCard.fireEvent(click);

    assertEquals("data/games/default/blackjack.json", selected.get());
  }

  @Test
  void buildScene_ClickCustomCard_CallbackWithNullPath() {
    AtomicReference<String> selected = new AtomicReference<>("unset");
    TemplatePickerScreen picker = new TemplatePickerScreen();
    Scene scene = picker.buildScene(selected::set, () -> {}, TEST_WIDTH, TEST_HEIGHT);
    VBox root = (VBox) scene.getRoot();
    FlowPane grid = (FlowPane) root.getChildren().get(GRID_CHILD_INDEX);
    VBox customCard = (VBox) grid.getChildren().getLast();

    MouseEvent click = new MouseEvent(
        MouseEvent.MOUSE_CLICKED,
        0, 0, 0, 0,
        MouseButton.PRIMARY,
        1,
        false, false, false, false,
        true, false, false,
        false, false, false,
        null);
    customCard.fireEvent(click);

    assertTrue(selected.get() == null);
  }

  @Test
  void buildScene_SpanishBundle_UsesLocalizedHeading() {
    TemplatePickerScreen picker = new TemplatePickerScreen(ResourceBundle.getBundle("i18n.Spanish"));
    Scene scene = picker.buildScene(s -> {}, () -> {}, TEST_WIDTH, TEST_HEIGHT);
    VBox root = (VBox) scene.getRoot();
    Label title = (Label) root.getChildren().get(1);
    assertEquals("Elige una plantilla de juego", title.getText());
  }
}
