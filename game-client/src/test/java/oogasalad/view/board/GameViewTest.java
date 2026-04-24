package oogasalad.view.board;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ResourceBundle;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;


/**
 * Tests the generic {@link GameView} BorderPane wrapper. The table view and action panel are both
 * supplied as opaque {@link Node}s so these tests remain decoupled from any specific game-type
 * rendering.
 *
 * @author Brian Chen
 */
class GameViewTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  @Test
  void constructor_placesTableCenterAndActionsRight() {
    Node table = new VBox();
    Node panel = new VBox();
    Button bottomRight = new Button();
    ResourceBundle ui = ResourceBundle.getBundle("i18n.English");
    GameView game = new GameView(table, panel, bottomRight, ui);
    assertTrue(game.getCenter() instanceof StackPane);
    StackPane centerStack = (StackPane) game.getCenter();
    assertSame(table, centerStack.getChildren().get(0));
    assertTrue(game.getRight() instanceof ScrollPane);
    ScrollPane actionScroll = (ScrollPane) game.getRight();
    assertSame(panel, actionScroll.getContent());
    assertSame(table, game.getTableView());
    assertSame(panel, game.getActionPanel());
    assertSame(bottomRight, game.getBottomRightControl());
  }

  @Test
  void constructor_rejectsNullTableView() {
    Node panel = new VBox();
    Button bottomRight = new Button();
    assertThrows(
        NullPointerException.class, () -> new GameView(null, panel, bottomRight));
  }

  @Test
  void constructor_rejectsNullActionPanel() {
    Node table = new VBox();
    Button bottomRight = new Button();
    assertThrows(NullPointerException.class, () -> new GameView(table, null, bottomRight));
  }

  @Test
  void constructor_rejectsNullBottomRightControl() {
    Node table = new VBox();
    Node panel = new VBox();
    assertThrows(NullPointerException.class, () -> new GameView(table, panel, null));
  }
}
