package oogasalad.view.board;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import javafx.application.Platform;
import oogasalad.model.config.ActionPanelConfigs;
import oogasalad.model.table.RulesTableState;
import oogasalad.view.controls.ActionPanel;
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
  void constructor_placesTableCenterAndActionsBottom() {
    RulesTableState table = new RulesTableState(List.of("p"), 500);
    BlackJackTableView bj = new BlackJackTableView(table, 40);
    ActionPanel panel = new ActionPanel(ActionPanelConfigs.forBlackjack());
    GameView game = new GameView(bj, panel);
    assertSame(bj, game.getCenter());
    assertSame(panel, game.getBottom());
    assertSame(bj, game.getBlackJackTableView());
    assertSame(panel, game.getActionPanel());
  }

  @Test
  void constructor_rejectsNullTableView() {
    ActionPanel panel = new ActionPanel(ActionPanelConfigs.forBlackjack());
    assertThrows(
        NullPointerException.class, () -> new GameView(null, panel));
  }

  @Test
  void constructor_rejectsNullActionPanel() {
    RulesTableState table = new RulesTableState(List.of("p"), 100);
    BlackJackTableView bj = new BlackJackTableView(table, 36);
    assertThrows(NullPointerException.class, () -> new GameView(bj, null));
  }
}
