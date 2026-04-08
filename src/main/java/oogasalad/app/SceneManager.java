package oogasalad.app;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.stage.Stage;
import oogasalad.app.poker.PokerGameLauncher;
import oogasalad.controller.ActionHandler;
import oogasalad.controller.GameController;
import oogasalad.model.config.ActionPanelConfig;
import oogasalad.model.config.ActionPanelConfigs;
import oogasalad.model.config.GameFactory;
import oogasalad.model.engine.GameEngine;
import oogasalad.model.player.BankrollTracker;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.composable.ComposableGameRules;
import oogasalad.model.table.RulesTableState;
import oogasalad.model.table.UnoRulesTableState;
import oogasalad.util.RulesTextLoader;
import oogasalad.view.board.BlackJackTableView;
import oogasalad.view.board.CardGameTableView;
import oogasalad.view.board.GameView;
import oogasalad.view.board.UnoTableView;
import oogasalad.view.controls.ActionPanel;

/**
 * Owns the Stage and coordinates scene transitions: Welcome → Game Select → Game.
 * Game launchers are registered via {@link #registerGameLauncher}.
 *
 * @author Allen Yao
 * @author Brian Chen
 * @author Michael Setji
 * @author Lydia Jung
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
  private final RulesTextLoader rulesTextLoader = new RulesTextLoader();
  private ResourceBundle uiText;

  public SceneManager(Stage primaryStage) {
    this.primaryStage = Objects.requireNonNull(primaryStage, "primaryStage");
    this.uiText = ResourceBundle.getBundle(DEFAULT_UI_BUNDLE);
    registerBuiltInGames();
  }

  /**
   * Registers a game launcher for the given game type.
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
    int startingBalance = BankrollTracker.getInstance().getBankroll();
    GameFactory factory = new GameFactory();
    GameEngine gameEngine =
        factory.createEngine("data/games/blackjack.json", List.of(playerName), startingBalance);
    GameController gameController = new GameController(gameEngine, gameEngine);
    ComposableGameRules rules = requireComposableRules(gameEngine.rules(), "blackjack");

    RulesTableState table = requireRulesTableState(gameController.latestState());
    ActionPanelConfig blackjackPanelConfig =
        withStartingStackBetScale(ActionPanelConfigs.forBlackjack(uiText), table.balance(playerName));
    BlackJackTableView tableView =
        new BlackJackTableView(
            table, CARD_WIDTH, uiText, null, blackjackPanelConfig.chipDenominations());
    tableView.refresh(table);

    ActionPanel panel = new ActionPanel(blackjackPanelConfig, uiText);
    ActionHandler actionHandler = new ActionHandler(panel, gameController, playerName);
    GamePhase[] previousPhase = new GamePhase[] {null};
    gameController.addStateObserver(state -> {
      refreshBlackjackViews(state, rules, tableView, panel, playerName, previousPhase);
      syncBankroll(state, playerName);
    });
    refreshBlackjackViews(table, rules, tableView, panel, playerName, previousPhase);

    showGameScene(tableView, panel, actionHandler, "window.title.blackjack", "blackjack");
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

    showGameScene(tableView, panel, actionHandler, "window.title.uno", "uno");
  }

  private void registerBuiltInGames() {
    registerGameLauncher("blackjack", this::launchBlackjack);

    PokerGameLauncher pokerLauncher = new PokerGameLauncher(
        primaryStage, () -> this.uiText, SCENE_WIDTH, SCENE_HEIGHT,
        this::showGameSelect, this::applySharedStyling);
    registerGameLauncher("poker", pokerLauncher::launch);
    registerGameLauncher("uno", this::launchUno);
  }

  private void showGameScene(
      Node tableViewNode,
      ActionPanel panel,
      ActionHandler actionHandler,
      String titleKey,
      String gameType) {
    GameView root =
        new GameView(
            tableViewNode, panel, primaryStage, uiText, gameType, rulesTextLoader);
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

  private static void syncBankroll(GameTable state, String playerName) {
    if (state instanceof RulesTableState table) {
      BankrollTracker.getInstance().setBankroll(table.balance(playerName));
    }
  }

  private static RulesTableState requireRulesTableState(GameTable state) {
    if (state instanceof RulesTableState rulesTableState) {
      return rulesTableState;
    }
    throw new IllegalStateException("Expected RulesTableState from engine state");
  }

  private static ComposableGameRules requireComposableRules(GameRules rules, String gameType) {
    if (rules instanceof ComposableGameRules composableRules) {
      return composableRules;
    }
    throw new IllegalStateException(
        "Expected ComposableGameRules for %s, but got %s"
            .formatted(gameType, rules.getClass().getSimpleName()));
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
        config.chipDenominations(),
        config.useSimpleBetting());
  }

  private static void refreshBlackjackViews(
      GameTable state,
      GameRules rules,
      CardGameTableView tableView,
      ActionPanel panel,
      String playerId,
      GamePhase[] previousPhaseHolder) {
    RulesTableState table = requireRulesTableState(state);
    GamePhase phase = table.phase();

    if (phase == GamePhase.BETTING && previousPhaseHolder[0] != GamePhase.BETTING) {
      panel.resetForNewRound();
    }

    boolean isPlayerTurn = playerId.equals(table.activePlayerId());
    boolean showBets = isPlayerTurn && phase == GamePhase.BETTING;
    panel.showBetControls(showBets);
    panel.updateChipState(table.balance(playerId), table.bet(playerId));
    panel.updateAvailableActions(rules.availableActions(playerId, table));

    tableView.refresh(table);
    previousPhaseHolder[0] = phase;
  }

  private static void refreshViewsFromState(
      GameTable state,
      GameRules rules,
      CardGameTableView tableView,
      ActionPanel panel,
      String playerId,
      GamePhase[] previousPhaseHolder) {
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
