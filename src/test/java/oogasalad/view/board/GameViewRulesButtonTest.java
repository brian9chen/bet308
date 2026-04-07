package oogasalad.view.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.ResourceBundle;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import oogasalad.model.config.ActionPanelConfigs;
import oogasalad.model.table.RulesTableState;
import oogasalad.util.RulesTextLoader;
import oogasalad.view.controls.ActionPanel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

/**
 * Rules-button wiring for {@link GameView}; needs JavaFX stage thread.
 *
 * @author Lydia Jung
 */
@ExtendWith(ApplicationExtension.class)
class GameViewRulesButtonTest {

  private Stage hostStage;

  @Start
  void start(Stage stage) {
    hostStage = stage;
    stage.setScene(new Scene(new Pane(), 1, 1));
    stage.show();
  }

  @Test
  void rulesConstructor_addsHowToPlayButtonWithEnglishLabel() {
    RulesTableState table = new RulesTableState(List.of("p"), 500);
    BlackJackTableView bj = new BlackJackTableView(table, 40);
    ResourceBundle en = ResourceBundle.getBundle("i18n.English");
    ActionPanel panel = new ActionPanel(ActionPanelConfigs.forBlackjack(en), en);
    RulesTextLoader loader = new RulesTextLoader();
    GameView view = new GameView(bj, panel, hostStage, en, "blackjack", loader);
    assertNotNull(view.getTop());
    assertInstanceOf(HBox.class, view.getTop());
    HBox top = (HBox) view.getTop();
    assertEquals(2, top.getChildren().size());
    assertInstanceOf(Button.class, top.getChildren().get(1));
    Button rulesBtn = (Button) top.getChildren().get(1);
    assertEquals(en.getString("rules.rulesButton"), rulesBtn.getText());
  }

  @Test
  void rulesConstructor_addsHowToPlayButtonWithSpanishLabel() {
    RulesTableState table = new RulesTableState(List.of("p"), 500);
    BlackJackTableView bj = new BlackJackTableView(table, 40);
    ResourceBundle es = ResourceBundle.getBundle("i18n.Spanish");
    ActionPanel panel = new ActionPanel(ActionPanelConfigs.forBlackjack(es), es);
    GameView view =
        new GameView(bj, panel, hostStage, es, "blackjack", new RulesTextLoader());
    HBox top = (HBox) view.getTop();
    Button rulesBtn = (Button) top.getChildren().get(1);
    assertEquals(es.getString("rules.rulesButton"), rulesBtn.getText());
  }

  @Test
  void rulesConstructor_rejectsNullRulesLoader() {
    RulesTableState table = new RulesTableState(List.of("p"), 100);
    BlackJackTableView bj = new BlackJackTableView(table, 40);
    ResourceBundle en = ResourceBundle.getBundle("i18n.English");
    ActionPanel panel = new ActionPanel(ActionPanelConfigs.forBlackjack(en), en);
    assertThrows(
        NullPointerException.class,
        () -> new GameView(bj, panel, hostStage, en, "blackjack", null));
  }
}
