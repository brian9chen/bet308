package oogasalad.view.board;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.ResourceBundle;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.StackPane;
import oogasalad.view.controls.ActionPanel;
import oogasalad.view.controls.ActionPanelConfigs;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;


/**
 * Tests the GameView class.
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
    TestTableState table = new TestTableState(List.of("p"), 500);
    BlackJackTableView bj = new BlackJackTableView(table, 40);
    ActionPanel panel = new ActionPanel(ActionPanelConfigs.forBlackjack());
    Button bottomRight = new Button();
    ResourceBundle ui = ResourceBundle.getBundle("i18n.English");
    GameView game = new GameView(bj, panel, bottomRight, ui);
    assertTrue(game.getCenter() instanceof StackPane);
    StackPane centerStack = (StackPane) game.getCenter();
    assertSame(bj, centerStack.getChildren().get(0));
    assertTrue(game.getRight() instanceof ScrollPane);
    ScrollPane actionScroll = (ScrollPane) game.getRight();
    assertSame(panel, actionScroll.getContent());
    assertSame(bj, game.getTableView());
    assertSame(panel, game.getActionPanel());
    assertSame(bottomRight, game.getBottomRightControl());
  }

  @Test
  void constructor_rejectsNullTableView() {
    ActionPanel panel = new ActionPanel(ActionPanelConfigs.forBlackjack());
    Button bottomRight = new Button();
    assertThrows(
        NullPointerException.class, () -> new GameView(null, panel, bottomRight));
  }

  @Test
  void constructor_rejectsNullActionPanel() {
    TestTableState table = new TestTableState(List.of("p"), 100);
    BlackJackTableView bj = new BlackJackTableView(table, 36);
    Button bottomRight = new Button();
    assertThrows(NullPointerException.class, () -> new GameView(bj, null, bottomRight));
  }

  @Test
  void constructor_rejectsNullBottomRightControl() {
    TestTableState table = new TestTableState(List.of("p"), 100);
    BlackJackTableView bj = new BlackJackTableView(table, 36);
    ActionPanel panel = new ActionPanel(ActionPanelConfigs.forBlackjack());
    assertThrows(NullPointerException.class, () -> new GameView(bj, panel, null));
  }
}
