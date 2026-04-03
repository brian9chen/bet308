package oogasalad.app;

import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.stage.Stage;
import oogasalad.controller.ActionHandler;
import oogasalad.controller.GameController;
import oogasalad.model.config.ActionPanelConfigs;
import oogasalad.model.engine.GameEngine;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.blackjack.BlackjackRules;
import oogasalad.model.rules.poker.PokerRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.table.RulesTableState;
import oogasalad.view.board.BlackJackTableView;
import oogasalad.view.board.CardGameTableView;
import oogasalad.view.board.GameView;
import oogasalad.view.board.PokerTableView;
import oogasalad.view.controls.ActionPanel;

/**
 * Owns the Stage; swaps scenes (splash -> menu -> game -> menu). Dispatches to
 * game-specific scene builders via {@link #showGame(String)}.
 *
 * @author Allen Yao
 * @author Brian Chen
 */
public class SceneManager {

  private static final double SCENE_WIDTH = 960;
  private static final double SCENE_HEIGHT = 640;
  private static final double CARD_WIDTH = 64;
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
    Consumer<String> onGameSelected = this::showGame;
    Consumer<String> onLanguageChanged = this::setLanguageBundle;
    SplashScreen splash = new SplashScreen(uiText);
    Scene splashScene = splash.buildScene(
        onGameSelected, onLanguageChanged, SCENE_WIDTH, SCENE_HEIGHT
    );
    applySharedStyling(splashScene);
    primaryStage.setTitle(uiText.getString("window.title.app"));
    primaryStage.setScene(splashScene);
    primaryStage.show();
  }

  /**
   * Dispatches to the correct game scene builder based on game type string.
   *
   * @param gameType e.g. "blackjack", "poker"
   */
  public void showGame(String gameType) {
    switch (gameType) {
      case "blackjack" -> showBlackjack();
      case "poker" -> showPoker();
      default -> throw new IllegalArgumentException("Unknown game type: " + gameType);
    }
  }

  /**
   * Shows the blackjack scene and wires engine-controller-view integration.
   */
  public void showBlackjack() {
    String playerName = uiText.getString("player.you");
    GameEngine gameEngine = new GameEngine(List.of(playerName));
    GameController gameController = new GameController(gameEngine, gameEngine);
    GameRules rules = gameEngine.rules();

    RulesTableState table = requireRulesTableState(gameController.latestState());
    BlackJackTableView tableView =
        new BlackJackTableView(table, CARD_WIDTH, uiText, (BlackjackRules) rules);
    tableView.refresh(table);

    ActionPanel panel = new ActionPanel(ActionPanelConfigs.forBlackjack(uiText), uiText);
    ActionHandler actionHandler = new ActionHandler(panel, gameController, playerName);
    GamePhase[] previousPhase = new GamePhase[] {null};
    gameController.addStateObserver(state ->
        refreshViewsFromState(state, rules, tableView, panel, playerName, previousPhase)
    );
    refreshViewsFromState(table, rules, tableView, panel, playerName, previousPhase);

    showGameScene(tableView, panel, actionHandler, "window.title.blackjack");
  }

  /**
   * Shows the poker scene and wires engine-controller-view integration. Injects {@link PokerRules}
   * into the same generic {@link GameEngine} used by every game type.
   */
  public void showPoker() {
    String playerName = uiText.getString("player.you");
    PokerRules pokerRules = new PokerRules("texas_holdem", 10, 20, 2, 5);
    RulesTableState table = new RulesTableState(List.of(playerName), 1000);
    GameEngine gameEngine = new GameEngine(pokerRules, table, new Random());
    gameEngine.setupTable();
    GameController gameController = new GameController(gameEngine, gameEngine);
    GameRules rules = gameEngine.rules();

    PokerTableView tableView = new PokerTableView(table, CARD_WIDTH, uiText);
    tableView.refresh(table);

    ActionPanel panel = new ActionPanel(ActionPanelConfigs.forPoker(uiText), uiText);
    ActionHandler actionHandler = new ActionHandler(panel, gameController, playerName);
    GamePhase[] previousPhase = new GamePhase[] {null};
    gameController.addStateObserver(state ->
        refreshViewsFromState(state, rules, tableView, panel, playerName, previousPhase)
    );
    refreshViewsFromState(table, rules, tableView, panel, playerName, previousPhase);

    showGameScene(tableView, panel, actionHandler, "window.title.poker");
  }

  private void showGameScene(
      Node tableViewNode, ActionPanel panel, ActionHandler actionHandler, String titleKey) {
    GameView root = new GameView(tableViewNode, panel);
    Scene gameScene = new Scene(root, SCENE_WIDTH, SCENE_HEIGHT);
    applySharedStyling(gameScene);

    String title = uiText.containsKey(titleKey) ? uiText.getString(titleKey) : titleKey;
    primaryStage.setTitle(title);
    primaryStage.setScene(gameScene);
    root.setUserData(actionHandler);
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

  private static RulesTableState requireRulesTableState(GameTable state) {
    if (state instanceof RulesTableState rulesTableState) {
      return rulesTableState;
    }
    throw new IllegalStateException("Expected RulesTableState from engine state");
  }

  /**
   * Generic refresh: updates the action panel and table view from the latest engine state.
   * Works for any game type via the {@link CardGameTableView} interface.
   */
  private void refreshViewsFromState(
      GameTable state,
      GameRules rules,
      CardGameTableView tableView,
      ActionPanel panel,
      String playerId,
      GamePhase[] previousPhaseHolder
  ) {
    RulesTableState table = requireRulesTableState(state);
    GamePhase phase = table.phase();

    if (phase == GamePhase.BETTING && previousPhaseHolder[0] != GamePhase.BETTING) {
      panel.resetForNewRound();
    }

    panel.showBetControls(phase == GamePhase.BETTING && playerId.equals(table.activePlayerId()));
    panel.updateAvailableActions(rules.availableActions(playerId, table));

    tableView.refresh(table);
    previousPhaseHolder[0] = phase;
  }
}
