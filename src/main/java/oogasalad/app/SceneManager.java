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
import oogasalad.app.poker.PokerGameLauncher;
import oogasalad.controller.ActionHandler;
import oogasalad.controller.GameController;
import oogasalad.model.config.ActionPanelConfig;
import oogasalad.model.config.ActionPanelConfigs;
import oogasalad.model.engine.GameEngine;
import oogasalad.model.player.BankrollTracker;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.blackjack.BlackjackRules;
import oogasalad.model.table.RulesTableState;
import oogasalad.view.board.BlackJackTableView;
import oogasalad.view.board.CardGameTableView;
import oogasalad.view.board.GameView;
import oogasalad.view.controls.ActionPanel;

/**
 * Owns the Stage and coordinates scene transitions: Welcome -> Game Select -> Game.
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

  public SceneManager(Stage primaryStage) {
    this.primaryStage = Objects.requireNonNull(primaryStage, "primaryStage");
    this.uiText = ResourceBundle.getBundle(DEFAULT_UI_BUNDLE);
    registerBuiltInGames();
  }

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

  // =========================================================================
  // Blackjack (stays here — small enough, and mirrors the original pattern)
  // =========================================================================

  private void launchBlackjack() {
    String playerName = uiText.getString("player.you");
    int startingBalance = BankrollTracker.getInstance().getBankroll();
    GameEngine gameEngine = new GameEngine(List.of(playerName), startingBalance, new Random());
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
    gameController.addStateObserver(state -> {
        refreshBlackjackViews(state, rules, tableView, panel, playerName, previousPhase);
        syncBankroll(state, playerName);
    });
    refreshBlackjackViews(table, rules, tableView, panel, playerName, previousPhase);

    showGameScene(tableView, panel, actionHandler, "window.title.blackjack");
  }

  // =========================================================================
  // Game registration
  // =========================================================================

  private void registerBuiltInGames() {
    registerGameLauncher("blackjack", this::launchBlackjack);

    PokerGameLauncher pokerLauncher = new PokerGameLauncher(
        primaryStage, uiText, SCENE_WIDTH, SCENE_HEIGHT,
        this::showGameSelect, this::applySharedStyling);
    registerGameLauncher("poker", pokerLauncher::launch);
  }

  // =========================================================================
  // Shared helpers
  // =========================================================================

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
}
