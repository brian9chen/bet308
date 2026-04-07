package oogasalad.app;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.stage.Stage;
import oogasalad.controller.ActionHandler;
import oogasalad.controller.GameController;
import oogasalad.model.config.ActionPanelConfigs;
import oogasalad.model.config.ActionPanelConfig;
import oogasalad.model.config.GameFactory;
import oogasalad.model.engine.GameEngine;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.blackjack.BlackjackRules;
import oogasalad.model.rules.poker.PokerRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.table.RulesTableState;
import oogasalad.model.table.UnoRulesTableState;
import oogasalad.view.board.BlackJackTableView;
import oogasalad.view.board.CardGameTableView;
import oogasalad.view.board.GameView;
import oogasalad.view.board.PokerTableView;
import oogasalad.view.board.UnoTableView;
import oogasalad.view.controls.ActionPanel;

/**
 * Owns the Stage and coordinates scene transitions: Welcome → Game Select → Game.
 * Game launchers are registered via {@link #registerGameLauncher}, so adding a new
 * game type requires no modifications to this class.
 *
 * @author Allen Yao
 * @author Brian Chen
 * @author Michael Setji
 */
public class SceneManager {

  private static final Logger LOG = Logger.getLogger(SceneManager.class.getName());
  private static final double SCENE_WIDTH = 960;
  private static final double SCENE_HEIGHT = 640;
  private static final double CARD_WIDTH = 64;
  private static final String DEFAULT_UI_BUNDLE = "i18n.English";
  private static final int DEFAULT_BET_DIVISOR = 10;

  private final Stage primaryStage;
  private final Map<String, Runnable> gameLaunchers = new HashMap<>();
  private ResourceBundle uiText;

  /**
   * Creates a scene manager for the app's primary stage and registers all built-in
   * game launchers.
   *
   * @param primaryStage stage used to display all scenes
   */
  public SceneManager(Stage primaryStage) {
    this.primaryStage = Objects.requireNonNull(primaryStage, "primaryStage");
    this.uiText = ResourceBundle.getBundle(DEFAULT_UI_BUNDLE);
    registerBuiltInGames();
  }

  /**
   * Registers a game launcher for the given game type. When a tile with a matching
   * {@code gameType} is clicked, the provided launcher runs to build and show
   * the game scene.
   *
   * @param gameType identifier matching the {@code "gameType"} field in the game's JSON config
   * @param launcher runnable that sets up and displays the game scene
   */
  public void registerGameLauncher(String gameType, Runnable launcher) {
    gameLaunchers.put(
        Objects.requireNonNull(gameType, "gameType"),
        Objects.requireNonNull(launcher, "launcher")
    );
  }

  /**
   * Shows the welcome scene as the app's first screen. The Continue button advances
   * to the game selection screen.
   */
  public void showSplash() {
    Runnable onContinue = this::showGameSelect;
    Consumer<String> onLanguageChanged = this::setLanguageBundle;
    SplashScreen splash = new SplashScreen(uiText);
    Scene splashScene = splash.buildScene(
        onContinue, onLanguageChanged, SCENE_WIDTH, SCENE_HEIGHT
    );
    applySharedStyling(splashScene);
    primaryStage.setTitle(uiText.getString("window.title.app"));
    primaryStage.setScene(splashScene);
    primaryStage.show();
  }

  /**
   * Shows the game selection grid. Clicking a tile launches the corresponding game;
   * clicking Back returns to the welcome screen.
   */
  public void showGameSelect() {
    GameSelectController controller = new GameSelectController();
    List<GameSelectController.GameInfo> games = controller.loadAvailableGames(uiText);

    GameSelectView selectView = new GameSelectView(uiText, games);
    Scene selectScene = selectView.buildScene(
        this::showGame, this::showSplash, SCENE_WIDTH, SCENE_HEIGHT
    );
    applySharedStyling(selectScene);
    primaryStage.setTitle(uiText.getString("window.title.app"));
    primaryStage.setScene(selectScene);
  }

  /**
   * Dispatches to the registered game launcher for the given type. If no launcher
   * is registered, logs a warning and returns to the game selection screen.
   *
   * @param gameType identifier from the JSON config (e.g. "blackjack", "poker")
   */
  public void showGame(String gameType) {
    Runnable launcher = gameLaunchers.get(gameType);
    if (launcher == null) {
      LOG.log(Level.WARNING, "No launcher registered for game type: {0}", gameType);
      showGameSelect();
      return;
    }
    launcher.run();
  }


  private void launchBlackjack() {
    String playerName = uiText.getString("player.you");
    GameEngine gameEngine = new GameEngine(List.of(playerName));
    GameController gameController = new GameController(gameEngine, gameEngine);
    GameRules rules = gameEngine.rules();

    RulesTableState table = requireRulesTableState(gameController.latestState());
    ActionPanelConfig blackjackPanelConfig =
        withStartingStackBetScale(ActionPanelConfigs.forBlackjack(uiText), table.balance(playerName));
    BlackJackTableView tableView =
        new BlackJackTableView(
            table, CARD_WIDTH, uiText, (BlackjackRules) rules, blackjackPanelConfig.chipDenominations());
    tableView.refresh(table);

    ActionPanel panel = new ActionPanel(blackjackPanelConfig, uiText);
    ActionHandler actionHandler = new ActionHandler(panel, gameController, playerName);
    GamePhase[] previousPhase = new GamePhase[] {null};
    gameController.addStateObserver(state ->
        refreshViewsFromState(state, rules, tableView, panel, playerName, previousPhase)
    );
    refreshViewsFromState(table, rules, tableView, panel, playerName, previousPhase);

    showGameScene(tableView, panel, actionHandler, "window.title.blackjack");
  }


  private void launchPoker() {
    String playerName = uiText.getString("player.you");
    PokerRules pokerRules = new PokerRules("texas_holdem", 10, 20, 2, 5);
    RulesTableState table = new RulesTableState(List.of(playerName), 1000);
    GameEngine gameEngine = new GameEngine(pokerRules, table, new Random());
    gameEngine.setupTable();
    GameController gameController = new GameController(gameEngine, gameEngine);
    GameRules rules = gameEngine.rules();

    ActionPanelConfig pokerPanelConfig =
        withStartingStackBetScale(ActionPanelConfigs.forPoker(uiText), table.balance(playerName));
    PokerTableView tableView = new PokerTableView(
        table, CARD_WIDTH, uiText, pokerPanelConfig.chipDenominations());
    tableView.refresh(table);

    ActionPanel panel = new ActionPanel(pokerPanelConfig, uiText);
    ActionHandler actionHandler = new ActionHandler(panel, gameController, playerName);
    GamePhase[] previousPhase = new GamePhase[] {null};
    gameController.addStateObserver(state ->
        refreshViewsFromState(state, rules, tableView, panel, playerName, previousPhase)
    );
    refreshViewsFromState(table, rules, tableView, panel, playerName, previousPhase);

    showGameScene(tableView, panel, actionHandler, "window.title.poker");
  }

  private void launchUno() {
    String playerName = uiText.getString("player.you");
    GameFactory factory = new GameFactory();
    GameEngine gameEngine =
        factory.createEngine("data/games/uno.json", List.of(playerName), 1000);
    GameController gameController = new GameController(gameEngine, gameEngine);
    GameRules rules = gameEngine.rules();

    UnoRulesTableState table = requireUnoRulesTableState(gameController.latestState());
    UnoTableView tableView =
        new UnoTableView(
            table,
            CARD_WIDTH,
            uiText,
            rules,
            playerName,
            (cardId, wildColor) ->
                gameController.handleAction(
                    GameAction.playCard(playerName, cardId, wildColor)));
    tableView.refresh(table);

    ActionPanel panel = new ActionPanel(ActionPanelConfigs.forUno(uiText), uiText);
    ActionHandler actionHandler = new ActionHandler(panel, gameController, playerName);
    GamePhase[] previousPhase = new GamePhase[] {null};
    gameController.addStateObserver(
        state -> refreshViewsFromState(state, rules, tableView, panel, playerName, previousPhase));
    refreshViewsFromState(table, rules, tableView, panel, playerName, previousPhase);

    showGameScene(tableView, panel, actionHandler, "window.title.uno");
  }

  private void registerBuiltInGames() {
    registerGameLauncher("blackjack", this::launchBlackjack);
    registerGameLauncher("poker", this::launchPoker);
    registerGameLauncher("uno", this::launchUno);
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

  private static UnoRulesTableState requireUnoRulesTableState(GameTable state) {
    if (state instanceof UnoRulesTableState unoTable) {
      return unoTable;
    }
    throw new IllegalStateException("Expected UnoRulesTableState from engine state");
  }

  private static ActionPanelConfig withStartingStackBetScale(ActionPanelConfig config, int startingStack) {
    int safeStartingStack = Math.max(startingStack, 1);
    int minBet = Math.max(1, Math.min(config.minBet(), safeStartingStack));
    int maxBet = Math.max(minBet, safeStartingStack);
    int suggestedDefaultBet = Math.max(minBet, safeStartingStack / DEFAULT_BET_DIVISOR);
    int defaultBet = Math.max(minBet, Math.min(maxBet, Math.max(config.defaultBet(), suggestedDefaultBet)));
    return new ActionPanelConfig(
        config.buttons(),
        config.showBetControls(),
        minBet,
        maxBet,
        defaultBet,
        config.chipDenominations()
    );
  }


  private void refreshViewsFromState(
      GameTable state,
      GameRules rules,
      CardGameTableView tableView,
      ActionPanel panel,
      String playerId,
      GamePhase[] previousPhaseHolder
  ) {
    GamePhase phase = state.phase();

    if (phase == GamePhase.BETTING && previousPhaseHolder[0] != GamePhase.BETTING) {
      panel.resetForNewRound();
    }

    panel.showBetControls(phase == GamePhase.BETTING && playerId.equals(state.activePlayerId()));
    panel.updateChipState(state.balance(playerId), state.bet(playerId));
    panel.updateAvailableActions(rules.availableActions(playerId, state));

    tableView.refresh(state);
    previousPhaseHolder[0] = phase;
  }
}
