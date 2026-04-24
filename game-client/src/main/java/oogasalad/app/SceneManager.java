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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.DialogPane;
import javafx.stage.Stage;
import oogasalad.net.AccountSession;
import oogasalad.net.ApiException;
import oogasalad.net.ApiModels.MeResponse;
import oogasalad.net.ApiModels.PatchMeRequest;
import oogasalad.net.ClientSettings;
import oogasalad.net.GameServerClient;
import oogasalad.net.GameWire;
import oogasalad.net.LanguageCodes;
import oogasalad.net.NetworkGameDefinitions;
import oogasalad.net.RemoteGameplaySession;
import oogasalad.net.SessionStore;
import oogasalad.util.GameFileProvider;
import oogasalad.util.ResourcePaths;
import oogasalad.view.audio.ButtonClickSound;
import oogasalad.view.betting.ChipBettingModel;
import oogasalad.view.dialogs.ChipWalletDialog;
import oogasalad.view.dialogs.CloudSavesDialog;
import oogasalad.view.dialogs.LLMAuthoringDialog;
import oogasalad.view.dialogs.MultiplayerCreateDialog;
import oogasalad.view.dialogs.MultiplayerCreateDialog.CreatedRoomInfo;
import oogasalad.view.dialogs.MultiplayerJoinDialog;
import oogasalad.view.play.GameSessionPresenter;
import oogasalad.view.screens.AccountProfileScreen;
import oogasalad.view.screens.AuthGateScreen;
import oogasalad.view.screens.AuthoringEntryScreen;
import oogasalad.view.screens.SplashScreen;
import oogasalad.view.screens.TemplatePickerScreen;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.model.config.GameValidator;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.runtime.PlayerState;
import oogasalad.view.authoring.AuthoringView;

/**
 * Application coordinator: owns the {@link Stage}, drives navigation between screens, and manages
 * the auth/session lifecycle. All JavaFX node construction lives in the {@code view} layer;
 * this class only calls {@link Stage#setScene(Scene)} with scenes built by view objects.
 *
 * @author Allen Yao
 * @author Michael Setji
 * @author Brian Chen
 */
public class SceneManager {

  private static final Logger LOG = Logger.getLogger(SceneManager.class.getName());

  private static final double SCENE_WIDTH = 1280;
  private static final double SCENE_HEIGHT = 960;
  private static final String DEFAULT_UI_BUNDLE = "i18n.English";

  private final Stage primaryStage;
  private ResourceBundle uiText;

  private final SessionStore sessionStore = new SessionStore();
  private GameServerClient apiClient = GameServerClient.fromSettings();
  /** Dedicated client for {@code POST /rooms} — may point at a different host than auth. */
  private final GameServerClient multiplayerClient =
      new GameServerClient(ClientSettings.multiplayerBaseUrl());
  private AccountSession accountSession = AccountSession.guestSession();

  private GameplaySession activeGameplaySession;
  private String activeGamePlayerId;

  private final ChipBettingModel chipBetting = new ChipBettingModel();

  /**
   * Single-thread executor for off-FX AI/LLM work. Shared across game sessions so that only one
   * AI decision runs at a time regardless of how many sessions the user has started.
   */
  private final ExecutorService aiExecutor =
      Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "oogasalad-ai-decision");
        t.setDaemon(true);
        return t;
      });

  /**
   * Creates a scene manager for the app's primary stage.
   *
   * @param primaryStage stage used to display all scenes
   */
  public SceneManager(Stage primaryStage) {
    this.primaryStage = Objects.requireNonNull(primaryStage, "primaryStage");
    this.uiText = ResourceBundle.getBundle(DEFAULT_UI_BUNDLE);
  }

  // ---------------------------------------------------------------------------
  // Entry point
  // ---------------------------------------------------------------------------

  /**
   * Entry point: resume a saved session when possible, otherwise show the auth gate (login /
   * register / guest), then the main splash.
   */
  public void showEntry() {
    LOG.info("Auth server URL: " + apiClient.baseUrl());
    LOG.info("Multiplayer URL: " + multiplayerClient.baseUrl());
    if (!tryRestoreSession()) {
      showAuthGate();
    }
  }

  /**
   * Attempts to load a saved token and auto-resume the session.
   *
   * @return {@code true} if a valid session was restored and the splash was shown
   */
  private boolean tryRestoreSession() {
    try {
      loadApiClientFromStore();
      String tok = sessionStore.loadToken();
      if (tok == null || tok.isBlank()) {
        return false;
      }
      MeResponse me = apiClient.getMe(tok);
      accountSession = new AccountSession(
          false, tok, me.userId(), me.email(), me.displayName(),
          me.chipBalance(), me.language(), me.avatarId());
      applyAccountLanguage();
      showSplashInternal();
      return true;
    } catch (IOException e) {
      LOG.log(Level.FINE, "No saved session or could not read store: " + e.getMessage());
    } catch (ApiException e) {
      LOG.log(Level.FINE, "Saved token invalid; showing sign-in: " + e.getMessage());
      clearSessionStoreSilently();
    }
    return false;
  }

  private void loadApiClientFromStore() throws IOException {
    String savedUrl = sessionStore.loadSavedBaseUrlOrNull();
    apiClient = (savedUrl != null && !savedUrl.isBlank())
        ? new GameServerClient(savedUrl)
        : GameServerClient.fromSettings();
  }

  // ---------------------------------------------------------------------------
  // Auth / session management
  // ---------------------------------------------------------------------------

  private void showAuthGate() {
    AuthGateScreen gate = new AuthGateScreen(uiText, apiClient);
    Scene scene = gate.buildScene(
        (auth, client) -> onLoginSuccess(auth, client),
        () -> {
          accountSession = AccountSession.guestSession();
          showSplashInternal();
        },
        SCENE_WIDTH, SCENE_HEIGHT);
    applySharedStyling(scene);
    primaryStage.setTitle(uiText.getString("window.title.app"));
    primaryStage.setScene(scene);
    primaryStage.show();
  }

  private void onLoginSuccess(AccountSession auth, GameServerClient client) {
    accountSession = auth;
    apiClient = client;
    try {
      sessionStore.saveToken(auth.token(), client.baseUrl());
    } catch (IOException e) {
      LOG.log(Level.WARNING, "Could not persist session token", e);
    }
    applyAccountLanguage();
    showSplashInternal();
  }

  private void logoutToGuest() {
    clearSessionStoreSilently();
    accountSession = AccountSession.guestSession();
    apiClient = GameServerClient.fromSettings();
    uiText = ResourceBundle.getBundle(DEFAULT_UI_BUNDLE);
    primaryStage.setTitle(uiText.getString("window.title.app"));
    showSplashInternal();
  }

  private void refreshProfileFromServer() {
    if (accountSession.isGuest() || accountSession.token() == null) {
      return;
    }
    try {
      MeResponse me = apiClient.getMe(accountSession.token());
      accountSession = accountSession.withProfile(me);
      applyAccountLanguage();
    } catch (ApiException ex) {
      LOG.log(Level.INFO, "Profile refresh failed; staying signed out: " + ex.getMessage());
      accountSession = AccountSession.guestSession();
      clearSessionStoreSilently();
    }
  }

  private void applyAccountLanguage() {
    if (accountSession.isGuest()) {
      return;
    }
    String bundle = LanguageCodes.bundleNameForCode(accountSession.languageCode());
    if (!bundle.equals(uiText.getBaseBundleName())) {
      uiText = ResourceBundle.getBundle(bundle);
      primaryStage.setTitle(uiText.getString("window.title.app"));
    }
  }

  private void setLanguageBundle(String bundleName) {
    uiText = ResourceBundle.getBundle(bundleName);
    primaryStage.setTitle(uiText.getString("window.title.app"));
    if (!accountSession.isGuest() && accountSession.token() != null) {
      syncLanguageToServer(bundleName);
    }
  }

  private void syncLanguageToServer(String bundleName) {
    String code = LanguageCodes.fromBundleName(bundleName);
    CompletableFuture.runAsync(() -> {
      try {
        MeResponse me = apiClient.patchMe(
            accountSession.token(), new PatchMeRequest(code, null, null));
        Platform.runLater(() -> accountSession = accountSession.withProfile(me));
      } catch (ApiException ex) {
        LOG.log(Level.FINE, "Could not sync language to server: " + ex.getMessage());
      }
    });
  }

  private void clearSessionStoreSilently() {
    try {
      sessionStore.clear();
    } catch (IOException ignored) {
    }
  }

  // ---------------------------------------------------------------------------
  // Screen navigation
  // ---------------------------------------------------------------------------

  /**
   * Shows the splash scene where the user picks a game definition to play.
   */
  public void showSplash() {
    if (activeGameplaySession != null) {
      activeGameplaySession.closeSession();
    }
    activeGameplaySession = null;
    activeGamePlayerId = null;
    showSplashInternal();
  }

  private void showSplashInternal() {
    refreshProfileFromServer();
    renderSplash();
  }

  private void renderSplash() {
    SplashScreen splash = new SplashScreen(uiText);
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
        this::openCreateMultiplayerRoomDialog,
        this::openJoinMultiplayerRoomDialog,
        this::showAccountProfile,
        accountSession.isGuest() ? null : accountSession.avatarId(),
        accountSession.isGuest() ? null : Long.valueOf(accountSession.chipBalance()),
        SCENE_WIDTH, SCENE_HEIGHT);
    applySharedStyling(scene);
    ButtonClickSound.install(scene.getRoot());
    primaryStage.setTitle(uiText.getString("window.title.app"));
    primaryStage.setMinWidth(SCENE_WIDTH * 0.75);
    primaryStage.setMinHeight(SCENE_HEIGHT * 0.75);
    primaryStage.setScene(scene);
    primaryStage.show();
  }

  private void showAccountProfile() {
    refreshProfileFromServer();
    AccountProfileScreen profile = new AccountProfileScreen();
    Scene scene = profile.buildScene(
        accountSession, uiText,
        this::showSplashInternal, this::showAuthGate,
        this::openCloudSavesDialog, this::logoutToGuest,
        this::openChipWalletDemoDialog, this::applyAvatarSelectionIfChanged,
        SCENE_WIDTH, SCENE_HEIGHT);
    applySharedStyling(scene);
    ButtonClickSound.install(scene.getRoot());
    primaryStage.setTitle(uiText.getString("profile.windowTitle"));
    primaryStage.setScene(scene);
    primaryStage.show();
  }

  /**
   * Authoring hub: create from template or edit an existing game file.
   */
  public void showAuthoringEntry() {
    AuthoringEntryScreen hub = new AuthoringEntryScreen(uiText);
    Scene scene = hub.buildScene(
        () -> showTemplatePicker(this::showAuthoringEntry),
        this::showAuthoring, this::showLLMAuthoringDialog, this::showSplash,
        SCENE_WIDTH, SCENE_HEIGHT);
    applySharedStyling(scene);
    primaryStage.setTitle(uiText.getString("authoringEntry.windowTitle"));
    primaryStage.setScene(scene);
  }

  private void showLLMAuthoringDialog() {
    LLMAuthoringDialog.show(primaryStage, uiText, this::showAuthoring);
  }

  /**
   * Shows the template picker screen for creating a new game from a template.
   *
   * @param returnFromTemplateHandler navigation when the user leaves without starting authoring
   */
  public void showTemplatePicker(Runnable returnFromTemplateHandler) {
    TemplatePickerScreen picker = new TemplatePickerScreen(uiText);
    Scene scene = picker.buildScene(
        this::showAuthoringFromTemplate, returnFromTemplateHandler, SCENE_WIDTH, SCENE_HEIGHT);
    applySharedStyling(scene);
    primaryStage.setTitle(uiText.getString("templatePicker.windowTitle"));
    primaryStage.setScene(scene);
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
    return new AuthoringView(primaryStage, uiText,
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
    Scene scene = new Scene(view, SCENE_WIDTH, SCENE_HEIGHT);
    applySharedStyling(scene);
    primaryStage.setTitle(uiText.getString("authoring.windowTitle"));
    primaryStage.setScene(scene);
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
      chipBetting.reset();
      GameDefinition definition = loadDefinition(definitionPath);
      String playerName = uiText.getString("player.you");
      AuthoredGameEngine engine =
          new AuthoredGameEngine(definition, List.of(playerName), new Random());
      applyChipBalanceToEngine(engine, playerName);

      activeGameplaySession = engine;
      activeGamePlayerId = playerName;

      GameSessionPresenter presenter = buildPresenter(engine, playerName, definitionPath);
      presenter.configureEngine(engine);

      primaryStage.setTitle(fileNameFromPath(definitionPath));
      primaryStage.setScene(presenter.buildScene(SCENE_WIDTH, SCENE_HEIGHT));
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
    chipBetting.reset();
    String playerName = uiText.getString("player.you");
    AuthoredGameEngine engine =
        new AuthoredGameEngine(definition, List.of(playerName), new Random());
    applyChipBalanceToEngine(engine, playerName);

    activeGameplaySession = engine;
    activeGamePlayerId = playerName;

    String pathHint = layoutHintPath != null ? layoutHintPath.toString() : "memory/game.json";
    GameSessionPresenter presenter = buildPresenter(engine, playerName, pathHint);
    presenter.configureEngine(engine);

    primaryStage.setTitle(resolveGameTitle(definition, pathHint));
    primaryStage.setScene(presenter.buildScene(SCENE_WIDTH, SCENE_HEIGHT));
    engine.start();
  }

  private void showNetworkGame(
      String roomId, String displayName, GameServerClient.CreateRoomResponse createdRoomMeta) {
    try {
      chipBetting.reset();
      RemoteGameplaySession session = buildRemoteSession(roomId, displayName, createdRoomMeta);
      activeGameplaySession = session;
      activeGamePlayerId = displayName;

      GameSessionPresenter presenter = buildPresenter(session, displayName, session.gameType());
      primaryStage.setTitle(uiText.getString("multiplayer.sessionTitle"));
      primaryStage.setScene(presenter.buildNetworkScene(roomId, session, SCENE_WIDTH, SCENE_HEIGHT));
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
    String token = accountSession.isGuest() ? null : accountSession.token();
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
    GameplaySession session = activeGameplaySession;
    String playerId = activeGamePlayerId;
    activeGameplaySession = null;
    activeGamePlayerId = null;

    OptionalLong finalBalance = snapshotLocalPlayerBalance(session, playerId);
    closeSession(session);

    if (finalBalance.isPresent() && !accountSession.isGuest()
        && accountSession.token() != null) {
      syncChipsAndNavigate(finalBalance.getAsLong());
    } else {
      showSplashInternal();
    }
  }

  /** Returns the local player's balance, or empty for remote sessions or on error. */
  private OptionalLong snapshotLocalPlayerBalance(GameplaySession session, String playerId) {
    if (session == null || session instanceof RemoteGameplaySession) {
      return OptionalLong.empty();
    }
    try {
      PlayerState ps = session.gameState().player(playerId);
      return ps != null ? OptionalLong.of(ps.balance()) : OptionalLong.empty();
    } catch (RuntimeException ignored) {
      return OptionalLong.empty();
    }
  }

  private static void closeSession(GameplaySession session) {
    if (session != null) {
      session.closeSession();
    }
  }

  private void syncChipsAndNavigate(long balance) {
    long bal = Math.max(0L, balance);
    CompletableFuture.runAsync(() -> {
      try {
        MeResponse me = apiClient.patchMe(
            accountSession.token(), new PatchMeRequest(null, null, bal));
        Platform.runLater(() -> {
          accountSession = accountSession.withProfile(me);
          showSplashInternal();
        });
      } catch (ApiException ex) {
        LOG.log(Level.FINE, "Could not sync chips: " + ex.getMessage());
        Platform.runLater(this::showSplashInternal);
      }
    });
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
    alert.setTitle(uiText.getString("multiplayer.roomEndedTitle"));
    alert.setHeaderText(uiText.getString("multiplayer.roomEndedTitle"));
    alert.setContentText(uiText.getString("multiplayer.roomEndedDetail"));
    applyDialogCss(alert.getDialogPane());
    alert.showAndWait();
  }

  private void showNetworkErrorAlert(String code) {
    Alert err = new Alert(Alert.AlertType.ERROR, code != null ? code : "");
    err.setHeaderText(uiText.getString("multiplayer.networkErrorTitle"));
    applyDialogCss(err.getDialogPane());
    err.showAndWait();
  }

  // ---------------------------------------------------------------------------
  // Profile / account operations
  // ---------------------------------------------------------------------------

  private void openChipWalletDemoDialog() {
    if (accountSession.isGuest() || accountSession.token() == null) {
      return;
    }
    ChipWalletDialog.show(
        primaryStage, uiText, accountSession.chipBalance(),
        newBalance -> runProfilePatchInBackground(
            () -> apiClient.patchMe(
                accountSession.token(), new PatchMeRequest(null, null, newBalance))));
  }

  private void applyAvatarSelectionIfChanged(String newAvatarId) {
    if (accountSession.isGuest() || accountSession.token() == null || newAvatarId == null) {
      return;
    }
    if (!newAvatarId.equals(accountSession.avatarId())) {
      runProfilePatchInBackground(
          () -> apiClient.patchMe(
              accountSession.token(), new PatchMeRequest(null, newAvatarId, null)));
    }
  }

  private void runProfilePatchInBackground(Supplier<MeResponse> patchCall) {
    CompletableFuture.runAsync(() -> {
      try {
        MeResponse me = patchCall.get();
        Platform.runLater(() -> {
          accountSession = accountSession.withProfile(me);
          showAccountProfile();
        });
      } catch (ApiException ex) {
        Platform.runLater(() -> {
          Alert err = new Alert(Alert.AlertType.ERROR, ex.getMessage());
          applyDialogCss(err.getDialogPane());
          err.showAndWait();
        });
      }
    });
  }

  private void openCloudSavesDialog() {
    if (accountSession.isGuest() || accountSession.token() == null) {
      return;
    }
    CloudSavesDialog.show(
        primaryStage, uiText, apiClient, accountSession.token(),
        path -> Platform.runLater(() -> safeCall(() -> showAuthoredGame(normalize(path)),
            "Failed to play cloud game")),
        path -> Platform.runLater(() -> safeCall(() -> showAuthoring(normalize(path)),
            "Failed to open cloud game in authoring")));
  }

  private void safeCall(Runnable action, String errorMessage) {
    try {
      action.run();
    } catch (RuntimeException ex) {
      LOG.log(Level.WARNING, errorMessage, ex);
    }
  }

  // ---------------------------------------------------------------------------
  // Multiplayer dialog triggers
  // ---------------------------------------------------------------------------

  private void openJoinMultiplayerRoomDialog() {
    String defaultName = accountSession.isGuest() ? "" : accountSession.email();
    MultiplayerJoinDialog.show(primaryStage, uiText, defaultName)
        .ifPresent(req -> showNetworkGame(req.roomId(), req.displayName(), null));
  }

  private void openCreateMultiplayerRoomDialog() {
    String defaultName = accountSession.isGuest() ? "" : accountSession.email();
    MultiplayerCreateDialog.show(primaryStage, uiText, defaultName, multiplayerClient)
        .ifPresent(info ->
            showNetworkGame(info.roomId(), info.displayName(), info.serverMeta()));
  }

  // ---------------------------------------------------------------------------
  // Helpers
  // ---------------------------------------------------------------------------

  private GameSessionPresenter buildPresenter(
      GameplaySession session, String playerName, String pathHint) {
    return new GameSessionPresenter(
        session, playerName, pathHint,
        chipBetting, uiText, primaryStage, aiExecutor, this::exitFromGameToSplash);
  }

  private GameDefinition loadDefinition(String definitionPath) throws IOException {
    Path path = ResourcePaths.resolveDataPrefixPath(definitionPath);
    GameDefinition def = new GameDefinitionLoader().load(path);
    new GameValidator().validateAndLog(LOG, definitionPath, def);
    return def;
  }

  private void applyChipBalanceToEngine(AuthoredGameEngine engine, String playerName) {
    if (accountSession.isGuest()) {
      return;
    }
    PlayerState human = engine.gameState().player(playerName);
    if (human != null) {
      human.setBalance((int) Math.min(Integer.MAX_VALUE, accountSession.chipBalance()));
    }
  }

  private static String resolveGameTitle(GameDefinition definition, String pathHint) {
    return Optional.ofNullable(definition.meta())
        .map(m -> m.name())
        .filter(name -> name != null && !name.isBlank())
        .orElse(fileNameFromPath(pathHint));
  }

  private void applySharedStyling(Scene scene) {
    var css = getClass().getResource("/css/game.css");
    if (css != null) {
      scene.getStylesheets().add(css.toExternalForm());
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

  private static String normalize(Path path) {
    return path.toAbsolutePath().normalize().toString().replace('\\', '/');
  }
}
