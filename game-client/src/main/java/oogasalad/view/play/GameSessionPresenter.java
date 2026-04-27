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
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.runtime.CardInstance;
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
  private final String definitionPathHint;
  private final ChipBettingState chipBetting;
  private final ResourceBundle uiText;
  private final ExecutorService aiExecutor;
  private final Runnable onExitRequested;
  private final GameActionInputCollector actionInputCollector;
  private final ActionPanelController actionPanelController;
  private final GameTableViewCoordinator tableViewCoordinator;
  private String roundEndOverlayKey;
  private GameView gameView;

  /**
   * @param session            the active local or remote gameplay session
   * @param playerHint         local player seat id (local games) or display name (network games
   *                           until JOINED arrives)
   * @param definitionPathHint legacy hint kept for telemetry only; the table layout is now picked
   *                           from {@code definition.meta().tableLayout()}. Pass an empty string
   *                           for network games.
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
      String definitionPathHint,
      ChipBettingState chipBetting,
      ResourceBundle uiText,
      Stage primaryStage,
      ExecutorService aiExecutor,
      Runnable onExitRequested) {
    this.session = Objects.requireNonNull(session, "session");
    this.playerHint = Objects.requireNonNull(playerHint, "playerHint");
    this.definitionPathHint = definitionPathHint != null ? definitionPathHint : "";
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
    attachStateListener(tableView, actionPanel);
    return styledScene(gameView, width, height);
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

    BorderPane shell = new BorderPane();
    shell.setTop(tableViewCoordinator.buildLobbyBar(roomId, remoteSession));
    shell.setCenter(gameView);

    attachStateListener(tableHolder, actionPanel);
    return styledScene(shell, width, height);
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
    session.addStateListener(gs -> {
      String seatId = resolveSeatId();
      if (seatId == null) {
        return;
      }
      PlayerState ps = gs.player(seatId);
      chipBetting.updateChipState(ps.balance(), ps.currentBet());
      updateTableForState(tableRegion, gs, seatId);
      syncRoundEndOverlay(gs, seatId);
      updateActionPanel(actionPanel, seatId);
    });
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
    String pokemonLabel = formatPokemonActionLabel(actionName);
    if (pokemonLabel != null) {
      return pokemonLabel;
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

  /**
   * Returns a rich label for {@code useMoveN} actions — e.g. "Ember · fire · 40 (burn 20%)" —
   * by resolving the move tag on the current player's active Pokémon. Returns {@code null} when
   * the action isn't a Pokémon move so the caller can fall back to the resource-bundle path.
   */
  private String formatPokemonActionLabel(String actionName) {
    if (actionName == null || !actionName.startsWith("useMove")) {
      return null;
    }
    int index;
    try {
      index = Integer.parseInt(actionName.substring("useMove".length())) - 1;
    } catch (NumberFormatException e) {
      return null;
    }
    if (index < 0 || !session.hasRenderableState()) {
      return null;
    }
    GameState state = session.gameState();
    String currentPlayer = session.pendingPlayerId();
    if (currentPlayer == null || currentPlayer.isBlank()) {
      Object cp = state.getVariable("currentPlayer");
      currentPlayer = cp == null ? null : String.valueOf(cp);
    }
    if (currentPlayer == null || currentPlayer.isBlank()) {
      return null;
    }
    String zoneId = "active_" + currentPlayer;
    if (!state.hasZone(zoneId) || state.zone(zoneId).isEmpty()) {
      return null;
    }
    CardInstance ci = state.zone(zoneId).peekTop();
    CardTemplate t = state.getCardTemplate(ci.cardTypeId());
    if (t == null || t.tags() == null) {
      return null;
    }
    int seen = 0;
    for (String tag : t.tags()) {
      if (tag == null || !tag.startsWith("move:")) {
        continue;
      }
      if (seen == index) {
        return prettyMoveLabel(tag);
      }
      seen++;
    }
    return null;
  }

  private static String prettyMoveLabel(String moveTag) {
    String[] parts = moveTag.split(":", -1);
    String name = parts.length > 1 ? parts[1] : "Move";
    String type = parts.length > 2 ? parts[2] : "";
    String power = parts.length > 3 ? parts[3] : "";
    String kind = parts.length > 4 ? parts[4] : "";
    String status = parts.length > 5 ? parts[5] : "";
    String chance = parts.length > 6 ? parts[6] : "";
    StringBuilder sb = new StringBuilder(name);
    StringBuilder meta = new StringBuilder();
    if (!type.isBlank()) {
      meta.append(type);
    }
    if (!power.isBlank() && !"0".equals(power)) {
      if (meta.length() > 0) {
        meta.append(" · ");
      }
      meta.append(power);
    }
    if ("heal".equalsIgnoreCase(kind)) {
      if (meta.length() > 0) {
        meta.append(" · ");
      }
      meta.append("heal");
    }
    if (meta.length() > 0) {
      sb.append(" (").append(meta).append(")");
    }
    if (!status.isBlank()) {
      sb.append(" — ").append(status);
      if (!chance.isBlank()) {
        try {
          int pct = (int) Math.round(Double.parseDouble(chance) * 100);
          sb.append(" ").append(pct).append("%");
        } catch (NumberFormatException ignored) {
          // leave bare status when chance malformed
        }
      }
    }
    return sb.toString();
  }

}
