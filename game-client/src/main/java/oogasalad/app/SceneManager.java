package oogasalad.app;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.ResourceBundle;
import java.util.logging.Logger;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import oogasalad.env.EnvFile;
import oogasalad.model.ai.llm.LLMClient;
import oogasalad.model.ai.llm.OpenAIClient;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.model.config.GameValidator;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.net.AccountSession;
import oogasalad.net.GameServerClient;
import oogasalad.net.RemoteGameplaySession;
import oogasalad.util.GameFileProvider;
import oogasalad.util.ResourcePaths;
import oogasalad.view.SceneTheme;
import oogasalad.view.audio.ButtonClickSound;
import oogasalad.view.authoring.AuthoringView;
import oogasalad.view.dialogs.LLMAuthoringDialog;
import oogasalad.view.play.GameSessionPresenter;
import oogasalad.view.screens.AccountProfileScreen;
import oogasalad.view.screens.AuthGateScreen;
import oogasalad.view.screens.AuthoringEntryScreen;
import oogasalad.view.screens.SplashScreen;
import oogasalad.view.screens.TemplatePickerScreen;

/**
 * Application coordinator: owns the {@link Stage}, drives navigation between screens, and
 * delegates account/session and gameplay-session state to dedicated managers. All JavaFX node
 * construction lives in the {@code view} layer; this class only calls
 * {@link Stage#setScene(Scene)} with scenes built by view objects.
 *
 * @author Allen Yao
 * @author Michael Setji
 * @author Brian Chen
 * @author Lydia Jung
 * @author Andrew Li
 */
public class SceneManager {

  private static final Logger LOG = Logger.getLogger(SceneManager.class.getName());

  private static final double SCENE_WIDTH = 1280;
  private static final double SCENE_HEIGHT = 960;
  private static final double MIN_PRIMARY_SIZE_FRACTION = 0.75;
  private static final double MIN_PRIMARY_SCENE_W = SCENE_WIDTH * MIN_PRIMARY_SIZE_FRACTION;
  private static final double MIN_PRIMARY_SCENE_H = SCENE_HEIGHT * MIN_PRIMARY_SIZE_FRACTION;
  private static final double SPAWNED_WINDOW_OFFSET = 32;
  private static final String DEFAULT_UI_BUNDLE = "i18n.English";

  private record PrimarySceneOptions(
      boolean applyGameTheme,
      boolean installButtonClickSound,
      boolean setPrimaryMinToDefaultFraction,
      boolean showStage) {}

  private static final PrimarySceneOptions PRIMARY_SCENE_AUTH =
      new PrimarySceneOptions(true, false, false, true);
  private static final PrimarySceneOptions PRIMARY_SCENE_SPLASH =
      new PrimarySceneOptions(true, true, true, true);
  private static final PrimarySceneOptions PRIMARY_SCENE_PROFILE =
      new PrimarySceneOptions(true, true, false, true);
  private static final PrimarySceneOptions PRIMARY_SCENE_NAV_HUB =
      new PrimarySceneOptions(true, false, false, false);
  private static final PrimarySceneOptions PRIMARY_SCENE_GAMEPLAY =
      new PrimarySceneOptions(true, false, false, false);

  private final Stage primaryStage;
  private final AccountSessionManager accountSessionManager;
  private final GameplaySessionManager gameplaySessionManager;
  private final AccountInteractionCoordinator accountInteractionCoordinator;
  private final WindowSceneCoordinator windowSceneCoordinator;
  private final MultiplayerFlowCoordinator multiplayerFlowCoordinator;
  private final GameplaySessionLauncher gameplaySessionLauncher;
  private final AuthoredGameplayCoordinator authoredGameplayCoordinator;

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
    this.windowSceneCoordinator =
        new WindowSceneCoordinator(
            primaryStage,
            SCENE_WIDTH,
            SCENE_HEIGHT,
            MIN_PRIMARY_SCENE_W,
            MIN_PRIMARY_SCENE_H);
    this.multiplayerFlowCoordinator = new MultiplayerFlowCoordinator();
    this.gameplaySessionLauncher =
        new GameplaySessionLauncher(gameplaySessionManager, primaryStage, this::exitFromGameToSplash);
    this.authoredGameplayCoordinator =
        new AuthoredGameplayCoordinator(gameplaySessionManager, SceneManager::createLlmClient);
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
        windowSceneCoordinator.primarySceneWidthForNavigation(),
        windowSceneCoordinator.primarySceneHeightForNavigation());
    presentPrimaryScene(scene, uiText().getString("window.title.app"), PRIMARY_SCENE_AUTH);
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

  private void setThemeId(String themeId) {
    accountSessionManager.setThemeId(themeId);
    if (primaryStage.getScene() != null) {
      SceneTheme.applyGameStylesheet(primaryStage.getScene(), accountSessionManager.themeId());
    }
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
        this::openNewWindow,
        this::showAccountProfile,
        accountSession().isGuest() ? null : accountSession().avatarId(),
        accountSession().isGuest() ? null : Long.valueOf(accountSession().chipBalance()),
        accountSessionManager.themeId(),
        this::setThemeId,
        windowSceneCoordinator.primarySceneWidthForNavigation(),
        windowSceneCoordinator.primarySceneHeightForNavigation());
    presentPrimaryScene(scene, uiText().getString("window.title.app"), PRIMARY_SCENE_SPLASH);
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
        windowSceneCoordinator.primarySceneWidthForNavigation(),
        windowSceneCoordinator.primarySceneHeightForNavigation());
    presentPrimaryScene(scene, uiText().getString("profile.windowTitle"), PRIMARY_SCENE_PROFILE);
  }

  /**
   * Authoring hub: create from template or edit an existing game file.
   */
  public void showAuthoringEntry() {
    AuthoringEntryScreen hub = new AuthoringEntryScreen(uiText());
    Scene scene = hub.buildScene(
        () -> showTemplatePicker(this::showAuthoringEntry),
        this::showAuthoring, this::showLLMAuthoringDialog, this::showSplash,
        windowSceneCoordinator.primarySceneWidthForNavigation(),
        windowSceneCoordinator.primarySceneHeightForNavigation());
    presentPrimaryScene(
        scene, uiText().getString("authoringEntry.windowTitle"), PRIMARY_SCENE_NAV_HUB);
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
        windowSceneCoordinator.primarySceneWidthForNavigation(),
        windowSceneCoordinator.primarySceneHeightForNavigation());
    presentPrimaryScene(
        scene, uiText().getString("templatePicker.windowTitle"), PRIMARY_SCENE_NAV_HUB);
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
            view,
            windowSceneCoordinator.primarySceneWidthForNavigation(),
            windowSceneCoordinator.primarySceneHeightForNavigation());
    presentPrimaryScene(scene, uiText().getString("authoring.windowTitle"), PRIMARY_SCENE_NAV_HUB);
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
          authoredGameplayCoordinator.createEngine(
              definition, playerName, accountSession().chipBalance(), accountSession().isGuest());

      double w = windowSceneCoordinator.primarySceneWidthForNavigation();
      double h = windowSceneCoordinator.primarySceneHeightForNavigation();
      gameplaySessionLauncher.presentGameplay(
          uiText(),
          engine,
          playerName,
          p -> p.configureEngine(engine),
          GameSessionPresenter::buildScene,
          fileNameFromPath(definitionPath),
          w,
          h,
          this::attachGameplayPrimaryScene,
          engine::start);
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
        authoredGameplayCoordinator.createEngine(
            definition, playerName, accountSession().chipBalance(), accountSession().isGuest());

    String pathHint = layoutHintPath != null ? layoutHintPath.toString() : "memory/game.json";
    double w = windowSceneCoordinator.primarySceneWidthForNavigation();
    double h = windowSceneCoordinator.primarySceneHeightForNavigation();
    gameplaySessionLauncher.presentGameplay(
        uiText(),
        engine,
        playerName,
        p -> p.configureEngine(engine),
        GameSessionPresenter::buildScene,
        resolveGameTitle(definition, pathHint),
        w,
        h,
        this::attachGameplayPrimaryScene,
        engine::start);
  }

  private void showNetworkGame(
      String roomId, String displayName, GameServerClient.CreateRoomResponse createdRoomMeta) {
    try {
      gameplaySessionManager.chipBetting().reset();
      String token = accountSession().isGuest() ? null : accountSession().token();
      RemoteGameplaySession session =
          multiplayerFlowCoordinator.buildRemoteSession(
              roomId,
              displayName,
              token,
              createdRoomMeta,
              this::handleRemoteSessionDisconnect);
      double w = windowSceneCoordinator.primarySceneWidthForNavigation();
      double h = windowSceneCoordinator.primarySceneHeightForNavigation();
      gameplaySessionLauncher.presentGameplay(
          uiText(),
          session,
          displayName,
          presenter -> {},
          (p, width, height) -> p.buildNetworkScene(roomId, session, width, height),
          uiText().getString("multiplayer.sessionTitle"),
          w,
          h,
          this::attachGameplayPrimaryScene,
          session::start);
    } catch (IOException e) {
      throw new RuntimeException("Network game failed to start", e);
    }
  }

  private static LLMClient createLlmClient() {
    if (!EnvFile.isPresent("API_KEY")) {
      return null;
    }
    return new OpenAIClient(EnvFile.get("API_KEY"));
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

  private void openNewWindow() {
    Stage stage = new Stage();
    SceneManager spawnedManager = new SceneManager(stage);
    spawnedManager.accountSessionManager.applyWindowBootstrap(
        accountSessionManager.snapshotForNewWindow());
    copyWindowBounds(stage);
    spawnedManager.showSplashInternal();
  }

  /**
   * Shows a friendly message when the host server ends the room; other codes show an error.
   *
   * @param code reason string from the server or transport layer
   * @author Brian Chen
   */
  private void handleRemoteSessionDisconnect(String code) {
    if (multiplayerFlowCoordinator.shouldTreatAsRoomEndedByPeer(code)) {
      showRoomEndedAlert();
      exitFromGameToSplash();
    } else {
      showNetworkErrorAlert(code);
    }
  }

  private void showRoomEndedAlert() {
    Alert alert = new Alert(Alert.AlertType.INFORMATION);
    alert.setTitle(uiText().getString("multiplayer.roomEndedTitle"));
    alert.setHeaderText(uiText().getString("multiplayer.roomEndedTitle"));
    alert.setContentText(uiText().getString("multiplayer.roomEndedDetail"));
    windowSceneCoordinator.applyDialogCss(alert.getDialogPane());
    alert.showAndWait();
  }

  private void showNetworkErrorAlert(String code) {
    Alert err = new Alert(Alert.AlertType.ERROR, code != null ? code : "");
    err.setHeaderText(uiText().getString("multiplayer.networkErrorTitle"));
    windowSceneCoordinator.applyDialogCss(err.getDialogPane());
    err.showAndWait();
  }

  // ---------------------------------------------------------------------------
  // Helpers
  // ---------------------------------------------------------------------------

  private void attachGameplayPrimaryScene(Scene scene, String windowTitle) {
    presentPrimaryScene(scene, windowTitle, PRIMARY_SCENE_GAMEPLAY);
  }

  private void presentPrimaryScene(Scene scene, String windowTitle, PrimarySceneOptions options) {
    if (options.applyGameTheme()) {
      SceneTheme.applyGameStylesheet(scene, accountSessionManager.themeId());
    }
    if (options.installButtonClickSound()) {
      ButtonClickSound.install(scene.getRoot());
    }
    if (options.setPrimaryMinToDefaultFraction()) {
      primaryStage.setMinWidth(MIN_PRIMARY_SCENE_W);
      primaryStage.setMinHeight(MIN_PRIMARY_SCENE_H);
    }
    primaryStage.setTitle(windowTitle);
    windowSceneCoordinator.setPrimaryScene(scene);
    if (options.showStage()) {
      primaryStage.show();
    }
  }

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

  private void showValidationAlert(List<String> issues) {
    Alert alert = new Alert(Alert.AlertType.WARNING);
    alert.setTitle(uiText().getString("authoring.play.cannotPlayTitle"));
    alert.setHeaderText(uiText().getString("authoring.play.validationErrorsHeader"));
    alert.setContentText(String.join("\n", issues));
    alert.showAndWait();
  }

  private static String fileNameFromPath(String definitionPath) {
    return Path.of(definitionPath).getFileName().toString();
  }

  private void copyWindowBounds(Stage stage) {
    if (!primaryStage.isShowing()) {
      return;
    }
    if (primaryStage.getWidth() > 0) {
      stage.setWidth(primaryStage.getWidth());
    }
    if (primaryStage.getHeight() > 0) {
      stage.setHeight(primaryStage.getHeight());
    }
    stage.setX(primaryStage.getX() + SPAWNED_WINDOW_OFFSET);
    stage.setY(primaryStage.getY() + SPAWNED_WINDOW_OFFSET);
  }

  private ResourceBundle uiText() {
    return accountSessionManager.uiText();
  }

  private AccountSession accountSession() {
    return accountSessionManager.accountSession();
  }
}
