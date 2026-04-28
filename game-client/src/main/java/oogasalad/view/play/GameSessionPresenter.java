package oogasalad.view.play;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.concurrent.ExecutorService;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import oogasalad.model.betting.ChipBettingState;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.net.RemoteGameplaySession;
import oogasalad.view.SceneTheme;
import oogasalad.view.board.GameView;
import oogasalad.view.board.roundend.TableRoundEndPopup;

/**
 * Owns all UI for an active game session: builds the game scene, manages the dynamic action rail,
 * chip betting, AI advice, action-input dialogs, round-end overlay, and engine timing configuration.
 *
 * <p>Receives a {@link GameplaySession} (local or remote) and callbacks from the application
 * layer; never navigates or touches auth state directly.
 *
 * @author Allen Yao
 * @author Michael Setji
 */
public final class GameSessionPresenter {

  private final GameplaySession session;
  private final String playerHint;
  private final ChipBettingState chipBetting;
  private final ResourceBundle uiText;
  private final ExecutorService aiExecutor;
  private final Runnable onExitRequested;
  private final GameActionInputCollector actionInputCollector;
  private final ActionPanelController actionPanelController;
  private final GameTableViewCoordinator tableViewCoordinator;
  private String roundEndOverlayKey;
  private GameView gameView;
  private Node stateTableRegion;
  private VBox stateActionPanel;

  /**
   * @param session            the active local or remote gameplay session
   * @param playerHint         local player seat id (local games) or display name (network games
   *                           until JOINED arrives)
   * @param chipBetting        shared chip-tray state for the session; caller must reset it before
   *                           construction
   * @param uiText             localised strings
   * @param primaryStage       owner stage; used only for dialog parenting and CSS mirroring
   * @param aiExecutor         single-thread executor for off-FX AI/LLM work
   * @param onExitRequested    called when the player clicks Back or the engine fires an "exit"
   *                           action; the app layer is responsible for session teardown and
   *                           navigation
   */
  public GameSessionPresenter(
      GameplaySession session,
      String playerHint,
      ChipBettingState chipBetting,
      ResourceBundle uiText,
      Stage primaryStage,
      ExecutorService aiExecutor,
      Runnable onExitRequested) {
    this.session = Objects.requireNonNull(session, "session");
    this.playerHint = Objects.requireNonNull(playerHint, "playerHint");
    this.chipBetting = Objects.requireNonNull(chipBetting, "chipBetting");
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    Objects.requireNonNull(primaryStage, "primaryStage");
    this.aiExecutor = Objects.requireNonNull(aiExecutor, "aiExecutor");
    this.onExitRequested = Objects.requireNonNull(onExitRequested, "onExitRequested");
    this.actionInputCollector = new GameActionInputCollector(session, uiText, primaryStage);
    LlmAdviceCoordinator llmAdvice = new LlmAdviceCoordinator(uiText, primaryStage, aiExecutor);
    this.actionPanelController = new ActionPanelController(
        session,
        chipBetting,
        uiText,
        primaryStage,
        llmAdvice,
        this::formatActionLabel,
        this::handleActionWithDialogs,
        onExitRequested,
        this::dismissRoundEndOverlay);
    this.tableViewCoordinator = new GameTableViewCoordinator(session, uiText, playerHint);
  }

  // ---------------------------------------------------------------------------
  // Public scene builders
  // ---------------------------------------------------------------------------

  /**
   * Builds the game scene for a local (single-player / AI) session. Also registers the state
   * listener on the session — call this once per session.
   */
  public Scene buildScene(double width, double height) {
    Node tableView = tableViewCoordinator.createLocalTableView();
    VBox actionPanel = createActionPanel();
    gameView = new GameView(tableView, actionPanel, createBackButton(), uiText);
    wireRoundEndPeekDismiss();
    attachStateListener(tableView, actionPanel);
    Scene scene = styledScene(gameView, width, height);
    installCheatKeys(scene);
    return scene;
  }

  /**
   * Builds the game scene for a networked session, wrapping it with a lobby status bar. Also
   * registers the session's state listener — call this once per session.
   */
  public Scene buildNetworkScene(
      String roomId, RemoteGameplaySession remoteSession, double width, double height) {
    StackPane tableHolder = tableViewCoordinator.buildNetworkTableHolder();
    VBox actionPanel = createActionPanel();
    gameView = new GameView(tableHolder, actionPanel, createBackButton(), uiText);
    wireRoundEndPeekDismiss();

    BorderPane shell = new BorderPane();
    shell.setTop(tableViewCoordinator.buildLobbyBar(roomId, remoteSession));
    shell.setCenter(gameView);

    attachStateListener(tableHolder, actionPanel);
    Scene scene = styledScene(shell, width, height);
    installCheatKeys(scene);
    return scene;
  }

  /**
   * Injects JavaFX-based timing schedulers into an {@link AuthoredGameEngine}. Call this once per
   * engine, before {@code engine.start()}.
   */
  public void configureEngine(AuthoredGameEngine engine) {
    engine.setPhaseTransitionScheduler(
        (phaseName, startPhase) -> scheduleDelayed(phaseDelayMs(phaseName), startPhase));
    engine.setActionDelayScheduler(
        continuation -> scheduleDelayed(220, continuation));
    engine.setAiDecisionExecutor(
        (decide, apply) -> aiExecutor.execute(() -> {
          AIDecisionResult result = decide.get();
          Platform.runLater(() -> apply.accept(result));
        }));
  }

  // ---------------------------------------------------------------------------
  // Scene construction helpers
  // ---------------------------------------------------------------------------

  private static Scene styledScene(Parent root, double width, double height) {
    Scene scene = new Scene(root, width, height);
    SceneTheme.applyGameStylesheet(scene);
    return scene;
  }

  private static VBox createActionPanel() {
    VBox panel = new VBox(12);
    panel.setAlignment(Pos.TOP_CENTER);
    panel.setFillWidth(true);
    panel.setPadding(new Insets(14, 12, 14, 12));
    panel.getStyleClass().add("action-panel");
    return panel;
  }

  private Button createBackButton() {
    Button btn = new Button(uiText.getString("game.backButton"));
    btn.getStyleClass().addAll("action-btn", "btn-active");
    btn.setOnAction(e -> onExitRequested.run());
    return btn;
  }

  // ---------------------------------------------------------------------------
  // Engine timing configuration
  // ---------------------------------------------------------------------------

  private static long phaseDelayMs(String phaseName) {
    return switch (phaseName) {
      case "resolution" -> 350L;
      case "cleanup" -> 900L;
      default -> 0L;
    };
  }

  private static void scheduleDelayed(long delayMs, Runnable action) {
    if (delayMs <= 0) {
      action.run();
      return;
    }
    PauseTransition pause = new PauseTransition(Duration.millis(delayMs));
    pause.setOnFinished(e -> action.run());
    pause.play();
  }

  // ---------------------------------------------------------------------------
  // State listener
  // ---------------------------------------------------------------------------

  private void attachStateListener(Node tableRegion, VBox actionPanel) {
    this.stateTableRegion = tableRegion;
    this.stateActionPanel = actionPanel;
    session.addStateListener(this::refreshUiFromState);
  }

  private void refreshUiFromState(GameState gs) {
    String seatId = resolveSeatId();
    if (seatId == null) {
      return;
    }
    PlayerState ps = gs.player(seatId);
    chipBetting.updateChipState(ps.balance(), ps.currentBet());
    updateTableForState(stateTableRegion, gs, seatId);
    syncRoundEndOverlay(gs, seatId);
    updateActionPanel(stateActionPanel, seatId);
  }

  private void forceRefresh() {
    if (session.hasRenderableState()) {
      refreshUiFromState(session.gameState());
    }
  }

  private void installCheatKeys(Scene scene) {
    new CheatKeyHandler(session, this::resolveSeatId, this::forceRefresh).install(scene);
  }

  private String resolveSeatId() {
    return session instanceof RemoteGameplaySession r ? r.localPlayerId() : playerHint;
  }

  private void updateTableForState(Node tableRegion, GameState gs, String seatId) {
    tableViewCoordinator.updateTableForState(tableRegion, gs, seatId);
  }

  // ---------------------------------------------------------------------------
  // Round-end overlay
  // ---------------------------------------------------------------------------

  private void syncRoundEndOverlay(GameState gs, String playerName) {
    TableRoundEndPopup overlay = gameView.getTableRoundEndPopup();
    String result = gs.roundResults().get(playerName);

    if (result == null || !overlay.supportsResultToken(result)) {
      hideOverlayIfSettled(overlay);
      return;
    }
    String key = playerName + "|" + result;
    if (!key.equals(roundEndOverlayKey) || !overlay.isAwaitingUserDismiss()) {
      roundEndOverlayKey = key;
      overlay.showResult(result);
    }
  }

  private void hideOverlayIfSettled(TableRoundEndPopup overlay) {
    if (!overlay.isAwaitingUserDismiss()) {
      roundEndOverlayKey = null;
      overlay.hide();
    }
  }

  private void dismissRoundEndOverlay() {
    roundEndOverlayKey = null;
    if (gameView != null) {
      gameView.getTableRoundEndPopup().hide();
    }
  }

  private void wireRoundEndPeekDismiss() {
    gameView.getTableRoundEndPopup().setPeekBoardDismissCallback(this::dismissRoundEndOverlay);
  }

  // ---------------------------------------------------------------------------
  // Dynamic action panel
  // ---------------------------------------------------------------------------

  private void updateActionPanel(VBox actionPanel, String playerId) {
    actionPanelController.updateActionPanel(actionPanel, playerId);
  }

  // ---------------------------------------------------------------------------
  // Action input dialogs
  // ---------------------------------------------------------------------------

  private void handleActionWithDialogs(String actionName, List<Map<String, Object>> inputs) {
    actionInputCollector
        .collectActionPayload(actionName, inputs, this::formatActionLabel)
        .ifPresent(data -> {
          session.handleAction(actionName, data);
          dismissRoundEndOverlay();
        });
  }

  // ---------------------------------------------------------------------------
  // Utilities
  // ---------------------------------------------------------------------------

  private String formatActionLabel(String actionName) {
    if ("raise".equalsIgnoreCase(actionName)) {
      return uiText.getString("action.bet");
    }
    String camelKey = "action." + actionName;
    String lowerKey = "action." + actionName.toLowerCase(Locale.ROOT);
    if (uiText.containsKey(camelKey)) {
      return uiText.getString(camelKey);
    }
    if (uiText.containsKey(lowerKey)) {
      return uiText.getString(lowerKey);
    }
    return String.format(uiText.getString("game.actionFallbackFormat"), actionName);
  }

}
