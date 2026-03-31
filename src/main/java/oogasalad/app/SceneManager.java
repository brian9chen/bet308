package oogasalad.app;

import java.util.List;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.scene.Scene;
import javafx.stage.Stage;
import oogasalad.model.config.ActionPanelConfigs;
import oogasalad.model.rules.cards.StandardPlayingCards;
import oogasalad.model.table.RulesTableState;
import oogasalad.view.board.BlackJackTableView;
import oogasalad.view.board.GameView;
import oogasalad.view.controls.ActionPanel;

/**
 * Owns the Stage; swaps scenes (splash → menu → game → menu).
 *
 * @author Allen Yao
 */
public class SceneManager {

  private static final double SCENE_WIDTH = 960;
  private static final double SCENE_HEIGHT = 640;
  private static final double CARD_WIDTH = 64;
  private static final int DEMO_STARTING_CHIPS = 1000;
  private static final int DEMO_BET = 50;
  private static final String DEFAULT_UI_BUNDLE = "i18n.English";

  private final Stage primaryStage;
  private ResourceBundle uiText;

  /**
   * Creates a scene manager for the app's primary stage.
   *
   * @param primaryStage stage used to display all scenes
   */
  public SceneManager(Stage primaryStage) {
    this.primaryStage = Objects.requireNonNull(primaryStage, "primaryStage");
    this.uiText = ResourceBundle.getBundle(DEFAULT_UI_BUNDLE);
  }

  /**
   * Shows the splash scene as the app's first screen.
   */
  public void showSplash() {
    Consumer<String> onLanguageChanged = this::setLanguageBundle;
    SplashScreen splash = new SplashScreen(uiText);
    Scene splashScene = splash.buildScene(
        this::showBlackjack, onLanguageChanged, SCENE_WIDTH, SCENE_HEIGHT
    );
    applySharedStyling(splashScene);
    primaryStage.setTitle(uiText.getString("window.title.app"));
    primaryStage.setScene(splashScene);
    primaryStage.show();
  }

  /**
   * Shows the blackjack scene. This currently displays a static preview table while engine wiring
   * is still in progress.
   */
  public void showBlackjack() {
    RulesTableState table = demoBlackjackTable(uiText);
    BlackJackTableView tableView = new BlackJackTableView(table, CARD_WIDTH, uiText);
    tableView.refreshBlackjack(table, true);

    ActionPanel panel = new ActionPanel(ActionPanelConfigs.forBlackjack(uiText), uiText);
    panel.updateAvailableActions(List.of());

    GameView root = new GameView(tableView, panel);
    Scene gameScene = new Scene(root, SCENE_WIDTH, SCENE_HEIGHT);
    applySharedStyling(gameScene);

    primaryStage.setTitle(uiText.getString("window.title.blackjack"));
    primaryStage.setScene(gameScene);
  }

  private void setLanguageBundle(String bundleName) {
    uiText = ResourceBundle.getBundle(bundleName);
    primaryStage.setTitle(uiText.getString("window.title.app"));
  }

  private void applySharedStyling(Scene scene) {
    var css = getClass().getResource("/css/game.css");
    if (css != null) {
      scene.getStylesheets().add(css.toExternalForm());
    }
  }

  private static RulesTableState demoBlackjackTable(ResourceBundle bundle) {
    String playerName = bundle.getString("player.you");
    RulesTableState table = new RulesTableState(List.of(playerName), DEMO_STARTING_CHIPS);
    table.setBet(playerName, DEMO_BET);
    var deck = StandardPlayingCards.singleDeckOrdered();
    var dealer = table.dealerHand();
    var player = table.playerHand(playerName);
    dealer.addCard(deck.get(0));
    dealer.addCard(deck.get(1));
    player.addCard(deck.get(2));
    player.addCard(deck.get(3));
    return table;
  }
}
