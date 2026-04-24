package oogasalad.app;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Random;
import java.util.ResourceBundle;
import java.util.logging.Logger;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.DialogPane;
import javafx.stage.Stage;
import oogasalad.net.AccountSession;
import oogasalad.net.ClientSettings;
import oogasalad.net.GameServerClient;
import oogasalad.net.GameWire;
import oogasalad.net.NetworkGameDefinitions;
import oogasalad.net.RemoteGameplaySession;
import oogasalad.util.GameFileProvider;
import oogasalad.util.ResourcePaths;
import oogasalad.view.audio.ButtonClickSound;
import oogasalad.view.dialogs.LLMAuthoringDialog;
import oogasalad.view.play.GameSessionPresenter;
import oogasalad.view.screens.AccountProfileScreen;
import oogasalad.view.screens.AuthGateScreen;
import oogasalad.view.screens.AuthoringEntryScreen;
import oogasalad.view.screens.SplashScreen;
import oogasalad.view.SceneTheme;
import oogasalad.view.screens.TemplatePickerScreen;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.model.config.GameValidator;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.view.authoring.AuthoringView;

/**
 * Application coordinator: owns the {@link Stage}, drives navigation between screens, and
 * delegates account/session and gameplay-session state to dedicated managers. All JavaFX node
 * construction lives in the {@code view} layer; this class only calls
 * {@link Stage#setScene(Scene)} with scenes built by view objects.
 *
 * @author Allen Yao
 * @author Michael Setji
 * @author Brian Chen
 */
public class SceneManager {

  private static final Logger LOG = Logger.getLogger(SceneManager.class.getName());

  private static final double SCENE_WIDTH = 1280;
  private static final double SCENE_HEIGHT = 960;
  private static final double MIN_PRIMARY_SCENE_W = SCENE_WIDTH * 0.75;
  private static final double MIN_PRIMARY_SCENE_H = SCENE_HEIGHT * 0.75;
  private static final String DEFAULT_UI_BUNDLE = "i18n.English";

  private final Stage primaryStage;
  private final AccountSessionManager accountSessionManager;
  private final GameplaySessionManager gameplaySessionManager;
  private final AccountInteractionCoordinator accountInteractionCoordinator;

  /**
   * Creates a scene manager for the app's primary stage.
   *
   * @param primaryStage stage used to display all scenes
   */
  public SceneManager(Stage primaryStage) {
    this.primaryStage = Objects.requireNonNull(primaryStage, "primaryStage");
    this.accountSessionManager = new AccountSessionManager(DEFAULT_UI_BUNDLE);
    this.gameplaySessionManager = new GameplaySessionManager();
    this.accountInteractionCoordinator =
        new AccountInteractionCoordinator(primaryStage, accountSessionManager);
  }

  // ---------------------------------------------------------------------------
  // Entry point
  // ---------------------------------------------------------------------------

  /**
   * Entry point: resume a saved session when possible, otherwise show the auth gate (login /
   * register / guest), then the main splash.
   */
  public void showEntry() {
    LOG.info("Auth server URL: " + accountSessionManager.apiClient().baseUrl());
    LOG.info("Multiplayer URL: " + accountSessionManager.multiplayerClient().baseUrl());
    if (accountSessionManager.tryRestoreSession()) {
      showSplashInternal();
    } else {
      showAuthGate();
    }
  }

  // ---------------------------------------------------------------------------
  // Auth / session management
  // ---------------------------------------------------------------------------

  private void showAuthGate() {
    AuthGateScreen gate = new AuthGateScreen(uiText(), accountSessionManager.apiClient());
    Scene scene = gate.buildScene(
        this::onLoginSuccess,
        () -> {
          accountSessionManager.logoutToGuest(DEFAULT_UI_BUNDLE);
          showSplashInternal();
        },
        primarySceneWidthForNavigation(), primarySceneHeightForNavigation());
    SceneTheme.applyGameStylesheet(scene);
    primaryStage.setTitle(uiText().getString("window.title.app"));
    setPrimaryScene(scene);
    primaryStage.show();
  }

  private void onLoginSuccess(AccountSession auth, GameServerClient client) {
    accountSessionManager.onLoginSuccess(auth, client);
    primaryStage.setTitle(uiText().getString("window.title.app"));
    showSplashInternal();
  }

  private void logoutToGuest() {
    accountSessionManager.logoutToGuest(DEFAULT_UI_BUNDLE);
    primaryStage.setTitle(uiText().getString("window.title.app"));
    showSplashInternal();
  }

  private void setLanguageBundle(String bundleName) {
    accountSessionManager.setLanguageBundle(bundleName);
    primaryStage.setTitle(uiText().getString("window.title.app"));
  }

  // ---------------------------------------------------------------------------
  // Screen navigation
  // ---------------------------------------------------------------------------

  /**
   * Shows the splash scene where the user picks a game definition to play.
   */
  public void showSplash() {
    gameplaySessionManager.closeAndClearSession();
    showSplashInternal();
  }

  private void showSplashInternal() {
    accountSessionManager.refreshProfileFromServer();
    renderSplash();
  }

  private void renderSplash() {
    SplashScreen splash = new SplashScreen(uiText());
    GameFileProvider gameFileProvider = new GameFileProvider();
    List<String> dataGameFiles =
        GameFileProvider.findAllAvailableGameConfigurations(GameFileProvider.GAMES_ROOT);

    Scene scene = splash.buildScene(
        this::showAuthoredGame,
        this::setLanguageBundle,
        this::showAuthoringEntry,
        gameFileProvider.getDefaultPlayableGames(),
        dataGameFiles,
        this::showAuthoring,
        () -> accountInteractionCoordinator.openCreateMultiplayerRoomDialog(
            info -> showNetworkGame(info.roomId(), info.displayName(), info.serverMeta())),
        () -> accountInteractionCoordinator.openJoinMultiplayerRoomDialog(
            (roomId, displayName) -> showNetworkGame(roomId, displayName, null)),
        this::showAccountProfile,
        accountSession().isGuest() ? null : accountSession().avatarId(),
        accountSession().isGuest() ? null : Long.valueOf(accountSession().chipBalance()),
        primarySceneWidthForNavigation(), primarySceneHeightForNavigation());
    SceneTheme.applyGameStylesheet(scene);
    ButtonClickSound.install(scene.getRoot());
    primaryStage.setTitle(uiText().getString("window.title.app"));
    primaryStage.setMinWidth(SCENE_WIDTH * 0.75);
    primaryStage.setMinHeight(SCENE_HEIGHT * 0.75);
    setPrimaryScene(scene);
    primaryStage.show();
  }

  private void showAccountProfile() {
    accountSessionManager.refreshProfileFromServer();
    AccountProfileScreen profile = new AccountProfileScreen();
    Scene scene = profile.buildScene(
        accountSession(), uiText(),
        this::showSplashInternal, this::showAuthGate,
        () -> accountInteractionCoordinator.openCloudSavesDialog(this::showAuthoredGame, this::showAuthoring),
        this::logoutToGuest,
        () -> accountInteractionCoordinator.openChipWalletDemoDialog(this::showAccountProfile),
        avatarId -> accountInteractionCoordinator.applyAvatarSelectionIfChanged(
            avatarId, this::showAccountProfile),
        primarySceneWidthForNavigation(), primarySceneHeightForNavigation());
    SceneTheme.applyGameStylesheet(scene);
    ButtonClickSound.install(scene.getRoot());
    primaryStage.setTitle(uiText().getString("profile.windowTitle"));
    setPrimaryScene(scene);
    primaryStage.show();
  }

  /**
   * Authoring hub: create from template or edit an existing game file.
   */
  public void showAuthoringEntry() {
    AuthoringEntryScreen hub = new AuthoringEntryScreen(uiText());
    Scene scene = hub.buildScene(
        () -> showTemplatePicker(this::showAuthoringEntry),
        this::showAuthoring, this::showLLMAuthoringDialog, this::showSplash,
        primarySceneWidthForNavigation(), primarySceneHeightForNavigation());
    SceneTheme.applyGameStylesheet(scene);
    primaryStage.setTitle(uiText().getString("authoringEntry.windowTitle"));
    setPrimaryScene(scene);
  }

  private void showLLMAuthoringDialog() {
    LLMAuthoringDialog.show(primaryStage, uiText(), this::showAuthoring);
  }

  /**
   * Shows the template picker screen for creating a new game from a template.
   *
   * @param returnFromTemplateHandler navigation when the user leaves without starting authoring
   */
  public void showTemplatePicker(Runnable returnFromTemplateHandler) {
    TemplatePickerScreen picker = new TemplatePickerScreen(uiText());
    Scene scene = picker.buildScene(
        this::showAuthoringFromTemplate, returnFromTemplateHandler,
        primarySceneWidthForNavigation(), primarySceneHeightForNavigation());
    SceneTheme.applyGameStylesheet(scene);
    primaryStage.setTitle(uiText().getString("templatePicker.windowTitle"));
    setPrimaryScene(scene);
  }

  /**
   * Opens the template picker with back navigation to the splash screen.
   */
  public void showTemplatePicker() {
    showTemplatePicker(this::showSplash);
  }

  /**
   * Opens the authoring environment pre-populated from a template definition.
   *
   * @param templatePath path to the template JSON, or null for a blank custom game
   */
  public void showAuthoringFromTemplate(String templatePath) {
    AuthoringView authoringView = buildAuthoringView();
    if (templatePath != null) {
      tryLoadTemplate(authoringView, templatePath);
    }
    showAuthoringView(authoringView);
  }

  /**
   * Shows the authoring environment, optionally loading an existing game definition.
   *
   * @param definitionPath path to existing game JSON, or null to create a new game
   */
  public void showAuthoring(String definitionPath) {
    AuthoringView authoringView = buildAuthoringView();
    if (definitionPath != null) {
      try {
        authoringView.loadDefinition(
            loadDefinition(definitionPath),
            ResourcePaths.resolveDataPrefixPath(definitionPath));
      } catch (IOException e) {
        throw new RuntimeException("Failed to load game for editing: " + definitionPath, e);
      }
    }
    showAuthoringView(authoringView);
  }

  private AuthoringView buildAuthoringView() {
    return new AuthoringView(primaryStage, uiText(),
        this::showAuthoredGame, this::showAuthoredGameFromDefinition, this::showSplash,
        new AuthoringSession());
  }

  private void tryLoadTemplate(AuthoringView view, String templatePath) {
    try {
      view.loadAsTemplate(loadDefinition(templatePath));
    } catch (IOException e) {
      LOG.warning("Failed to load template: " + templatePath + " — opening blank game");
    }
  }

  private void showAuthoringView(AuthoringView view) {
    Scene scene =
        new Scene(
            view, primarySceneWidthForNavigation(), primarySceneHeightForNavigation());
    SceneTheme.applyGameStylesheet(scene);
    primaryStage.setTitle(uiText().getString("authoring.windowTitle"));
    setPrimaryScene(scene);
  }

  // ---------------------------------------------------------------------------
  // Game session lifecycle
  // ---------------------------------------------------------------------------

  /**
   * Shows an authored game loaded from a JSON game definition file.
   *
   * @param definitionPath path to the game definition JSON
   */
  public void showAuthoredGame(String definitionPath) {
    try {
      gameplaySessionManager.chipBetting().reset();
      GameDefinition definition = loadDefinition(definitionPath);
      String playerName = uiText().getString("player.you");
      AuthoredGameEngine engine =
          new AuthoredGameEngine(definition, List.of(playerName), new Random());
      gameplaySessionManager.applyChipBalanceToEngine(
          engine, playerName, accountSession().chipBalance(), accountSession().isGuest());

      gameplaySessionManager.activateSession(engine, playerName);

      GameSessionPresenter presenter = gameplaySessionManager.buildPresenter(
          engine, playerName, definitionPath, uiText(), primaryStage, this::exitFromGameToSplash);
      presenter.configureEngine(engine);

      primaryStage.setTitle(fileNameFromPath(definitionPath));
      setPrimaryScene(
          presenter.buildScene(
              primarySceneWidthForNavigation(), primarySceneHeightForNavigation()));
      engine.start();
    } catch (IOException e) {
      throw new RuntimeException("Failed to load game definition: " + definitionPath, e);
    }
  }

  /**
   * Plays an in-memory game definition (e.g. quick play from authoring before save).
   */
  public void showAuthoredGameFromDefinition(GameDefinition definition, Path layoutHintPath) {
    Objects.requireNonNull(definition, "definition");
    List<String> issues = new GameValidator().validate(definition);
    if (GameValidator.hasErrors(issues)) {
      showValidationAlert(issues);
      return;
    }
    gameplaySessionManager.chipBetting().reset();
    String playerName = uiText().getString("player.you");
    AuthoredGameEngine engine =
        new AuthoredGameEngine(definition, List.of(playerName), new Random());
    gameplaySessionManager.applyChipBalanceToEngine(
        engine, playerName, accountSession().chipBalance(), accountSession().isGuest());

    gameplaySessionManager.activateSession(engine, playerName);

    String pathHint = layoutHintPath != null ? layoutHintPath.toString() : "memory/game.json";
    GameSessionPresenter presenter = gameplaySessionManager.buildPresenter(
        engine, playerName, pathHint, uiText(), primaryStage, this::exitFromGameToSplash);
    presenter.configureEngine(engine);

    primaryStage.setTitle(resolveGameTitle(definition, pathHint));
    setPrimaryScene(
        presenter.buildScene(
            primarySceneWidthForNavigation(), primarySceneHeightForNavigation()));
    engine.start();
  }

  private void showNetworkGame(
      String roomId, String displayName, GameServerClient.CreateRoomResponse createdRoomMeta) {
    try {
      gameplaySessionManager.chipBetting().reset();
      RemoteGameplaySession session = buildRemoteSession(roomId, displayName, createdRoomMeta);
      gameplaySessionManager.activateSession(session, displayName);

      GameSessionPresenter presenter = gameplaySessionManager.buildPresenter(
          session, displayName, session.gameType(), uiText(), primaryStage, this::exitFromGameToSplash);
      primaryStage.setTitle(uiText().getString("multiplayer.sessionTitle"));
      setPrimaryScene(
          presenter.buildNetworkScene(
              roomId,
              session,
              primarySceneWidthForNavigation(),
              primarySceneHeightForNavigation()));
      session.start();
    } catch (IOException e) {
      throw new RuntimeException("Network game failed to start", e);
    }
  }

  private RemoteGameplaySession buildRemoteSession(
      String roomId, String displayName, GameServerClient.CreateRoomResponse meta)
      throws IOException {
    GameDefinition preloaded = null;
    String gameTypeHint = "poker";
    if (meta != null) {
      gameTypeHint = meta.gameType();
      preloaded = NetworkGameDefinitions.load(meta.gameType());
    }
    String token = accountSession().isGuest() ? null : accountSession().token();
    URI wsUri = URI.create(ClientSettings.serverWebSocketBaseUrl() + "/ws/game/" + roomId);
    return new RemoteGameplaySession(
        preloaded, wsUri, token, displayName, gameTypeHint,
        msg -> Platform.runLater(() -> handleRemoteSessionDisconnect(msg)),
        Platform::runLater);
  }

  /**
   * Leaves an active game: pushes the latest chip balance for signed-in users, then returns to
   * splash.
   */
  private void exitFromGameToSplash() {
    OptionalLong finalBalance = gameplaySessionManager.snapshotLocalPlayerBalance();
    gameplaySessionManager.closeAndClearSession();

    if (finalBalance.isPresent() && accountSessionManager.isAuthenticated()) {
      accountSessionManager.syncChipsInBackground(finalBalance.getAsLong(), this::showSplashInternal);
    } else {
      showSplashInternal();
    }
  }

  /**
   * Shows a friendly message when the host server ends the room; other codes show an error.
   *
   * @param code reason string from the server or transport layer
   * @author Brian Chen
   */
  private void handleRemoteSessionDisconnect(String code) {
    String normalized = code == null ? "" : code.trim().toLowerCase(Locale.ROOT);
    if (isRoomEndedByPeer(normalized)) {
      showRoomEndedAlert();
      exitFromGameToSplash();
    } else {
      showNetworkErrorAlert(code);
    }
  }

  private static boolean isRoomEndedByPeer(String normalizedCode) {
    return "player_left".equals(normalizedCode)
        || GameWire.ROOM_CLOSED.equals(normalizedCode)
        || normalizedCode.contains("room_closed");
  }

  private void showRoomEndedAlert() {
    Alert alert = new Alert(Alert.AlertType.INFORMATION);
    alert.setTitle(uiText().getString("multiplayer.roomEndedTitle"));
    alert.setHeaderText(uiText().getString("multiplayer.roomEndedTitle"));
    alert.setContentText(uiText().getString("multiplayer.roomEndedDetail"));
    applyDialogCss(alert.getDialogPane());
    alert.showAndWait();
  }

  private void showNetworkErrorAlert(String code) {
    Alert err = new Alert(Alert.AlertType.ERROR, code != null ? code : "");
    err.setHeaderText(uiText().getString("multiplayer.networkErrorTitle"));
    applyDialogCss(err.getDialogPane());
    err.showAndWait();
  }

  // ---------------------------------------------------------------------------
  // Helpers
  // ---------------------------------------------------------------------------

  private GameDefinition loadDefinition(String definitionPath) throws IOException {
    Path path = ResourcePaths.resolveDataPrefixPath(definitionPath);
    GameDefinition def = new GameDefinitionLoader().load(path);
    new GameValidator().validateAndLog(LOG, definitionPath, def);
    return def;
  }

  private static String resolveGameTitle(GameDefinition definition, String pathHint) {
    return Optional.ofNullable(definition.meta())
        .map(m -> m.name())
        .filter(name -> name != null && !name.isBlank())
        .orElse(fileNameFromPath(pathHint));
  }

  /**
   * Preferred initial {@link Scene} width when replacing the primary scene: matches the current
   * stage width when the window is already visible so {@link Stage#setScene(Scene)} does not
   * briefly adopt the default 1280×960 scene size (which reads as a resize flash).
   */
  private double primarySceneWidthForNavigation() {
    if (primaryStage.isShowing()) {
      double w = primaryStage.getWidth();
      if (!Double.isNaN(w) && w > 0) {
        return Math.max(MIN_PRIMARY_SCENE_W, w);
      }
    }
    return SCENE_WIDTH;
  }

  private double primarySceneHeightForNavigation() {
    if (primaryStage.isShowing()) {
      double h = primaryStage.getHeight();
      if (!Double.isNaN(h) && h > 0) {
        return Math.max(MIN_PRIMARY_SCENE_H, h);
      }
    }
    return SCENE_HEIGHT;
  }

  /**
   * Replaces the primary stage scene without snapping the window back to the scene's initial
   * dimensions. JavaFX otherwise resizes the stage to match each new scene's constructor width
   * and height.
   */
  private void setPrimaryScene(Scene scene) {
    double w = primaryStage.getWidth();
    double h = primaryStage.getHeight();
    boolean maximized = primaryStage.isMaximized();
    boolean fullscreen = primaryStage.isFullScreen();
    boolean preserveBounds =
        primaryStage.isShowing()
            && !fullscreen
            && !maximized
            && !Double.isNaN(w)
            && !Double.isNaN(h)
            && w > 0
            && h > 0;

    primaryStage.setScene(scene);

    if (fullscreen) {
      primaryStage.setFullScreen(true);
    } else if (maximized) {
      primaryStage.setMaximized(true);
    } else if (preserveBounds) {
      primaryStage.setWidth(w);
      primaryStage.setHeight(h);
    }
  }

  private void applyDialogCss(DialogPane pane) {
    if (primaryStage.getScene() != null) {
      pane.getStylesheets().addAll(primaryStage.getScene().getStylesheets());
    }
  }

  private void showValidationAlert(List<String> issues) {
    Alert alert = new Alert(Alert.AlertType.WARNING);
    alert.setTitle("Cannot play");
    alert.setHeaderText("Fix validation errors before playing.");
    alert.setContentText(String.join("\n", issues));
    alert.showAndWait();
  }

  private static String fileNameFromPath(String definitionPath) {
    return Path.of(definitionPath).getFileName().toString();
  }

  private ResourceBundle uiText() {
    return accountSessionManager.uiText();
  }

  private AccountSession accountSession() {
    return accountSessionManager.accountSession();
  }
}
