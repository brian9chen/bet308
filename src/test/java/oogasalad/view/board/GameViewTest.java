package oogasalad.view.board;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.ResourceBundle;
import oogasalad.model.config.ActionPanelConfigs;
import oogasalad.model.table.RulesTableState;
import oogasalad.util.RulesTextLoader;
import oogasalad.view.controls.ActionPanel;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import util.JfxPlatformFixture;


/**
 * Unit tests for {@link GameView}.
 *
 * @author Brian Chen
 * @author Lydia Jung
 */
class GameViewTest {

  @BeforeAll
  static void initJavaFX() {
    JfxPlatformFixture.initToolkitIfNeeded();
  }

  @Test
  void constructor_placesTableCenterAndActionsBottom() {
    RulesTableState table = new RulesTableState(List.of("p"), 500);
    BlackJackTableView bj = new BlackJackTableView(table, 40);
    ActionPanel panel = new ActionPanel(ActionPanelConfigs.forBlackjack());
    GameView game = new GameView(bj, panel);
    assertSame(bj, game.getCenter());
    assertSame(panel, game.getBottom());
    assertSame(bj, game.getTableViewNode());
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

  @Test
  void rulesConstructor_rejectsNullOwnerStage() {
    RulesTableState table = new RulesTableState(List.of("p"), 100);
    BlackJackTableView bj = new BlackJackTableView(table, 40);
    ResourceBundle en = ResourceBundle.getBundle("i18n.English");
    ActionPanel panel = new ActionPanel(ActionPanelConfigs.forBlackjack(en), en);
    assertThrows(
        NullPointerException.class,
        () -> new GameView(bj, panel, null, en, "blackjack", new RulesTextLoader()));
  }
}
