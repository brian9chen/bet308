package oogasalad.app;

import java.util.List;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;
import oogasalad.model.config.ActionPanelConfigs;
import oogasalad.model.rules.cards.StandardPlayingCards;
import oogasalad.model.table.RulesTableState;
import oogasalad.view.board.BlackJackTableView;
import oogasalad.view.board.GameView;
import oogasalad.view.controls.ActionPanel;

/**
 * JavaFX entry point. Running this class opens a window with sample blackjack layout so you can
 * preview cards and panels before the full engine is wired. Replace the demo state in start() with
 * GameController-driven updates when the backend is ready.
 *
 * @author Brian Chen
 */
public class Main extends Application {

  private static final double PREVIEW_SCENE_WIDTH = 960;
  private static final double PREVIEW_SCENE_HEIGHT = 640;
  private static final double PREVIEW_CARD_WIDTH = 64;
  private static final int DEMO_STARTING_CHIPS = 1000;
  private static final int DEMO_BET = 50;

  @Override
  public void start(Stage stage) {
    RulesTableState table = demoBlackjackTable();
    BlackJackTableView tableView = new BlackJackTableView(table, PREVIEW_CARD_WIDTH);
    tableView.refreshBlackjack(table, true);

    ActionPanel panel = new ActionPanel(ActionPanelConfigs.forBlackjack());
    panel.updateAvailableActions(List.of());

    GameView root = new GameView(tableView, panel);

    Scene scene = new Scene(root, PREVIEW_SCENE_WIDTH, PREVIEW_SCENE_HEIGHT);
    var css = getClass().getResource("/css/game.css");
    if (css != null) {
      scene.getStylesheets().add(css.toExternalForm());
    }

    stage.setTitle("OogaSalad — UI preview");
    stage.setScene(scene);
    stage.show();
  }

  /**
   * A static table snapshot with one player, dealer upcard + hole, and a pair for the player so the
   * preview is not empty. Not wired to rules or randomness.
   */
  public static RulesTableState demoBlackjackTable() {
    RulesTableState table = new RulesTableState(List.of("You"), DEMO_STARTING_CHIPS);
    table.setBet("You", DEMO_BET);
    var deck = StandardPlayingCards.singleDeckOrdered();
    var dealer = table.dealerHand();
    var player = table.playerHand("You");
    dealer.addCard(deck.get(0));
    dealer.addCard(deck.get(1));
    player.addCard(deck.get(2));
    player.addCard(deck.get(3));
    return table;
  }

  public static void main(String[] args) {
    launch(args);
  }
}
