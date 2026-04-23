package oogasalad.app;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.ResourceBundle;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import com.google.gson.JsonObject;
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
import oogasalad.view.betting.ChipBalanceAdjustment;
import oogasalad.view.audio.ButtonClickSound;
import oogasalad.view.betting.ChipBettingModel;
import oogasalad.view.betting.ChipBettingPanel;
import oogasalad.view.dialogs.ChipWalletDialog;
import oogasalad.view.dialogs.CloudSavesDialog;
import oogasalad.view.dialogs.LLMAuthoringDialog;
import oogasalad.view.screens.AccountProfileScreen;
import oogasalad.view.screens.AuthGateScreen;
import oogasalad.view.screens.AuthoringEntryScreen;
import oogasalad.view.screens.SplashScreen;
import oogasalad.view.screens.TemplatePickerScreen;
import oogasalad.model.advice.LLMAdviceResult;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.AIPlayerHandler;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.model.config.GameValidator;
import oogasalad.util.ResourcePaths;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.view.authoring.AuthoringView;
import oogasalad.view.board.AuthoredTableView;
import oogasalad.view.board.GameView;
import oogasalad.view.board.PokerTableView;
import oogasalad.view.board.TableRoundEndPopup;

/**
 * Owns the {@link Stage}; swaps scenes (splash, authoring, local play, multiplayer create/join with
 * lobby bar, etc.).
 *
 * @author Allen Yao
 * @author Michael Setji
 * @author Brian Chen
 */
public class SceneManager {

  private static final Logger LOG = Logger.getLogger(SceneManager.class.getName());

  private static final double SCENE_WIDTH = 1280;
  private static final double SCENE_HEIGHT = 960;
  private static final double CARD_WIDTH = 72;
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

  /** Dedupes table round-end overlay when the state listener fires repeatedly for the same outcome. */
  private String authoredRoundEndOverlayKey;

  /** Current authored session root; used to dismiss the round-end overlay on player action or exit. */
  private GameView activeAuthoredGameView;

  private final ChipBettingModel chipBetting = new ChipBettingModel();
  private volatile boolean adviceRequestInFlight;

  /** Runs LLM / AI {@link oogasalad.model.ai.AIPlayerHandler#decide} work off the JavaFX thread. */
  private final ExecutorService aiDecisionExecutorService =
      Executors.newSingleThreadExecutor(
          r -> {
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

  /**
   * Entry point: resume a saved session when possible, otherwise auth gate (login / register /
   * guest), then the main splash.
   */
  public void showEntry() {
    LOG.info("Auth server URL: " + apiClient.baseUrl());
    LOG.info("Multiplayer URL: " + multiplayerClient.baseUrl());
    try {
      String savedUrl = sessionStore.loadSavedBaseUrlOrNull();
      if (savedUrl != null && !savedUrl.isBlank()) {
        apiClient = new GameServerClient(savedUrl);
      } else {
        apiClient = GameServerClient.fromSettings();
      }
      String tok = sessionStore.loadToken();
      if (tok != null && !tok.isBlank()) {
        MeResponse me = apiClient.getMe(tok);
        accountSession = new AccountSession(
            false,
            tok,
            me.userId(),
            me.email(),
            me.displayName(),
            me.chipBalance(),
            me.language(),
            me.avatarId());
        applyAccountLanguage();
        showSplashInternal();
        return;
      }
    } catch (IOException e) {
      LOG.log(Level.FINE, "No saved session or could not read store: " + e.getMessage());
    } catch (ApiException e) {
      LOG.log(Level.FINE, "Saved token invalid; showing sign-in: " + e.getMessage());
      try {
        sessionStore.clear();
      } catch (IOException ignored) {
      }
    }
    showAuthGate();
  }

  private void showAuthGate() {
    AuthGateScreen gate = new AuthGateScreen(uiText, apiClient);
    Scene scene = gate.buildScene(
        (auth, client) -> {
          accountSession = auth;
          apiClient = client;
          try {
            sessionStore.saveToken(auth.token(), client.baseUrl());
          } catch (IOException e) {
            LOG.log(Level.WARNING, "Could not persist session token", e);
          }
          applyAccountLanguage();
          showSplashInternal();
        },
        () -> {
          accountSession = AccountSession.guestSession();
          showSplashInternal();
        },
        SCENE_WIDTH,
        SCENE_HEIGHT
    );
    applySharedStyling(scene);
    primaryStage.setTitle(uiText.getString("window.title.app"));
    primaryStage.setScene(scene);
    primaryStage.show();
  }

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
      try {
        sessionStore.clear();
      } catch (IOException ignored) {
      }
    }
  }

  private void showAccountProfile() {
    refreshProfileFromServer();
    AccountProfileScreen profile = new AccountProfileScreen();
    Scene scene =
        profile.buildScene(
            accountSession,
            uiText,
            this::showSplashInternal,
            this::showAuthGate,
            this::openCloudSavesDialog,
            this::logoutToGuest,
            this::openChipWalletDemoDialog,
            this::applyAvatarSelectionIfChanged,
            SCENE_WIDTH,
            SCENE_HEIGHT);
    applySharedStyling(scene);
    ButtonClickSound.install(scene.getRoot());
    primaryStage.setTitle(uiText.getString("profile.windowTitle"));
    primaryStage.setScene(scene);
    primaryStage.show();
  }

  private void renderSplash() {
    SplashScreen splash = new SplashScreen(uiText);
    GameFileProvider gameFileProvider = new GameFileProvider();
    List<String> dataGameFiles =
        GameFileProvider.findAllAvailableGameConfigurations(GameFileProvider.GAMES_ROOT);
    String profileFabAvatarId =
        accountSession.isGuest() ? null : accountSession.avatarId();
    Long splashChipBalance =
        accountSession.isGuest() ? null : Long.valueOf(accountSession.chipBalance());
    Scene splashScene = splash.buildScene(
        this::showAuthoredGame,
        this::setLanguageBundle,
        this::showAuthoringEntry,
        gameFileProvider.getDefaultPlayableGames(),
        dataGameFiles,
        this::showAuthoring,
        this::openCreateMultiplayerRoomDialog,
        this::openJoinMultiplayerRoomDialog,
        this::showAccountProfile,
        profileFabAvatarId,
        splashChipBalance,
        SCENE_WIDTH,
        SCENE_HEIGHT
    );
    applySharedStyling(splashScene);
    ButtonClickSound.install(splashScene.getRoot());
    primaryStage.setTitle(uiText.getString("window.title.app"));
    primaryStage.setMinWidth(SCENE_WIDTH * 0.75);
    primaryStage.setMinHeight(SCENE_HEIGHT * 0.75);
    primaryStage.setScene(splashScene);
    primaryStage.show();
  }

  private void logoutToGuest() {
    try {
      sessionStore.clear();
    } catch (IOException e) {
      LOG.log(Level.WARNING, "Could not clear session file", e);
    }
    accountSession = AccountSession.guestSession();
    apiClient = GameServerClient.fromSettings();
    // Reset UI to the default bundle so the next signed-in user starts from a predictable
    // state (their own language is re-applied by applyAccountLanguage on login).
    uiText = ResourceBundle.getBundle(DEFAULT_UI_BUNDLE);
    primaryStage.setTitle(uiText.getString("window.title.app"));
    showSplashInternal();
  }

  private void openChipWalletDemoDialog() {
    if (accountSession.isGuest() || accountSession.token() == null) {
      return;
    }
    ChipWalletDialog.show(
        primaryStage,
        uiText,
        accountSession.chipBalance(),
        newBalance ->
            runProfilePatchInBackground(
                () ->
                    apiClient.patchMe(
                        accountSession.token(), new PatchMeRequest(null, null, newBalance))));
  }

  private void applyAvatarSelectionIfChanged(String newAvatarId) {
    if (accountSession.isGuest() || accountSession.token() == null || newAvatarId == null) {
      return;
    }
    if (newAvatarId.equals(accountSession.avatarId())) {
      return;
    }
    runProfilePatchInBackground(
        () ->
            apiClient.patchMe(
                accountSession.token(), new PatchMeRequest(null, newAvatarId, null)));
  }

  private void runProfilePatchInBackground(Supplier<MeResponse> patchMeCall) {
    CompletableFuture.runAsync(
        () -> {
          try {
            MeResponse me = patchMeCall.get();
            Platform.runLater(
                () -> {
                  accountSession = accountSession.withProfile(me);
                  showAccountProfile();
                });
          } catch (ApiException ex) {
            Platform.runLater(() -> showProfilePatchFailureAlert(ex));
          }
        });
  }

  private void showProfilePatchFailureAlert(ApiException ex) {
    Alert err = new Alert(Alert.AlertType.ERROR, ex.getMessage());
    styleDialog(err);
    err.showAndWait();
  }

  private void openCloudSavesDialog() {
    if (accountSession.isGuest() || accountSession.token() == null) {
      return;
    }
    CloudSavesDialog.show(
        primaryStage,
        uiText,
        apiClient,
        accountSession.token(),
        path -> Platform.runLater(() -> {
          try {
            String normalized = path.toAbsolutePath().normalize().toString().replace('\\', '/');
            showAuthoredGame(normalized);
          } catch (RuntimeException ex) {
            LOG.log(Level.WARNING, "Failed to play cloud game", ex);
          }
        }),
        path -> Platform.runLater(() -> {
          try {
            String normalized = path.toAbsolutePath().normalize().toString().replace('\\', '/');
            showAuthoring(normalized);
          } catch (RuntimeException ex) {
            LOG.log(Level.WARNING, "Failed to open cloud game in authoring", ex);
          }
        }));
  }

  /**
   * Authoring hub: create from template or edit an existing game file.
   */
  public void showAuthoringEntry() {
    AuthoringEntryScreen hub = new AuthoringEntryScreen(uiText);
    Scene scene = hub.buildScene(
        () -> showTemplatePicker(this::showAuthoringEntry),
        this::showAuthoring,
        this::showLLMAuthoringDialog,
        this::showSplash,
        SCENE_WIDTH,
        SCENE_HEIGHT
    );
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
   * @param returnFromTemplateHandler navigation when the user leaves the template picker without
   *                                  starting authoring (e.g. back to splash or authoring hub)
   */
  public void showTemplatePicker(Runnable returnFromTemplateHandler) {
    TemplatePickerScreen picker = new TemplatePickerScreen(uiText);
    Scene pickerScene = picker.buildScene(
        this::showAuthoringFromTemplate,
        returnFromTemplateHandler,
        SCENE_WIDTH,
        SCENE_HEIGHT
    );
    applySharedStyling(pickerScene);
    primaryStage.setTitle(uiText.getString("templatePicker.windowTitle"));
    primaryStage.setScene(pickerScene);
  }

  /**
   * Opens the template picker with back navigation to the splash screen.
   */
  public void showTemplatePicker() {
    showTemplatePicker(this::showSplash);
  }

  /**
   * Opens the authoring environment pre-populated from a template definition. The loaded definition
   * is treated as a new (unsaved) game so the original template file is not overwritten.
   *
   * @param templatePath path to the template JSON, or null for a blank custom game
   */
  public void showAuthoringFromTemplate(String templatePath) {
    AuthoringView authoringView =
        new AuthoringView(
            primaryStage,
            uiText,
            this::showAuthoredGame,
            this::showAuthoredGameFromDefinition,
            this::showSplash);

    if (templatePath != null) {
      try {
        GameDefinition definition = getDefinitionFromPath(templatePath);
        authoringView.loadAsTemplate(definition);
      } catch (IOException e) {
        LOG.warning("Failed to load template: " + templatePath + " — opening blank game");
        // Fall through to blank authoring
      }
    }

    Scene authoringScene = new Scene(authoringView, SCENE_WIDTH, SCENE_HEIGHT);
    applySharedStyling(authoringScene);
    primaryStage.setTitle(uiText.getString("authoring.windowTitle"));
    primaryStage.setScene(authoringScene);
  }

  private void setLanguageBundle(String bundleName) {
    uiText = ResourceBundle.getBundle(bundleName);
    primaryStage.setTitle(uiText.getString("window.title.app"));
    // No scene rebuild here: SplashScreen updates its own labels in place so the CSS
    // background does not flash.
    if (!accountSession.isGuest() && accountSession.token() != null) {
      String code = LanguageCodes.fromBundleName(bundleName);
      CompletableFuture.runAsync(() -> {
        try {
          MeResponse me = apiClient.patchMe(
              accountSession.token(),
              new PatchMeRequest(code, null, null));
          Platform.runLater(() -> accountSession = accountSession.withProfile(me));
        } catch (ApiException ex) {
          LOG.log(Level.FINE, "Could not sync language to server: " + ex.getMessage());
        }
      });
    }
  }

  /**
   * Flips the UI bundle to match the signed-in profile's saved language, so a user who picked
   * Spanish in a previous session sees Spanish UI on next login even though the app's default
   * bundle is English.
   */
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

  private void applySharedStyling(Scene scene) {
    var css = getClass().getResource("/css/game.css");
    if (css != null) {
      scene.getStylesheets().add(css.toExternalForm());
    }
  }

  /**
   * Shows the authoring environment, optionally loading an existing game definition.
   *
   * @param definitionPath path to existing game JSON, or null to create a new game
   */
  public void showAuthoring(String definitionPath) {
    AuthoringView authoringView =
        new AuthoringView(
            primaryStage,
            uiText,
            this::showAuthoredGame,
            this::showAuthoredGameFromDefinition,
            this::showSplash);

    if (definitionPath != null) {
      try {
        GameDefinition definition = getDefinitionFromPath(definitionPath);
        authoringView.loadDefinition(definition, ResourcePaths.resolveDataPrefixPath(definitionPath));
      } catch (IOException e) {
        throw new RuntimeException("Failed to load game for editing: " + definitionPath, e);
      }
    }

    Scene authoringScene = new Scene(authoringView, SCENE_WIDTH, SCENE_HEIGHT);
    applySharedStyling(authoringScene);
    primaryStage.setTitle(uiText.getString("authoring.windowTitle"));
    primaryStage.setScene(authoringScene);
  }

  /**
   * Shows an authored game loaded from a JSON game definition file.
   *
   * @param definitionPath path to the game definition JSON
   */
  public void showAuthoredGame(String definitionPath) {
    try {
      chipBetting.reset();
      GameDefinition definition = getDefinitionFromPath(definitionPath);
      String playerName = uiText.getString("player.you");
      AuthoredGameEngine engine =
          new AuthoredGameEngine(definition, List.of(playerName), new Random());
      if (!accountSession.isGuest()) {
        PlayerState human = engine.gameState().player(playerName);
        if (human != null) {
          int bal = (int) Math.min(Integer.MAX_VALUE, accountSession.chipBalance());
          human.setBalance(bal);
        }
      }
      activeGameplaySession = engine;
      activeGamePlayerId = playerName;
      authoredRoundEndOverlayKey = null;

      Pane tableView = createAuthoredTableView(definitionPath, engine, playerName, uiText);
      VBox actionPanel = createActionPanel();
      Button backButton = createBackToSplashButton();

      GameView root = new GameView(tableView, actionPanel, backButton, uiText);
      activeAuthoredGameView = root;
      attachAuthoredGameStateHandling(engine, tableView, actionPanel, playerName, root);
      configureEngineDelays(engine);
      Scene gameScene = new Scene(root, SCENE_WIDTH, SCENE_HEIGHT);
      applySharedStyling(gameScene);

      primaryStage.setTitle(fileNameFromPath(definitionPath));
      primaryStage.setScene(gameScene);

      engine.start();

    } catch (IOException e) {
      throw new RuntimeException("Failed to load game definition: " + definitionPath, e);
    }
  }

  /**
   * Plays an in-memory game definition (e.g. quick play from authoring before save). Uses
   * {@code layoutHintPath} only for layout selection (e.g. poker table) and window title fallback.
   */
  public void showAuthoredGameFromDefinition(GameDefinition definition, Path layoutHintPath) {
    Objects.requireNonNull(definition, "definition");
    List<String> issues = new GameValidator().validate(definition);
    if (GameValidator.hasErrors(issues)) {
      Alert alert = new Alert(Alert.AlertType.WARNING);
      alert.setTitle("Cannot play");
      alert.setHeaderText("Fix validation errors before playing.");
      alert.setContentText(String.join("\n", issues));
      alert.showAndWait();
      return;
    }
    chipBetting.reset();
    String playerName = uiText.getString("player.you");
    AuthoredGameEngine engine =
        new AuthoredGameEngine(definition, List.of(playerName), new Random());
    if (!accountSession.isGuest()) {
      PlayerState human = engine.gameState().player(playerName);
      if (human != null) {
        int bal = (int) Math.min(Integer.MAX_VALUE, accountSession.chipBalance());
        human.setBalance(bal);
      }
    }
    activeGameplaySession = engine;
    activeGamePlayerId = playerName;
    authoredRoundEndOverlayKey = null;

    String pathForLayout =
        layoutHintPath != null ? layoutHintPath.toString() : "memory/game.json";
    Pane tableView = createAuthoredTableView(pathForLayout, engine, playerName, uiText);
    VBox actionPanel = createActionPanel();
    Button backButton = createBackToSplashButton();

    GameView root = new GameView(tableView, actionPanel, backButton, uiText);
    activeAuthoredGameView = root;
    attachAuthoredGameStateHandling(engine, tableView, actionPanel, playerName, root);
    configureEngineDelays(engine);
    Scene gameScene = new Scene(root, SCENE_WIDTH, SCENE_HEIGHT);
    applySharedStyling(gameScene);

    String title =
        definition.meta() != null
                && definition.meta().name() != null
                && !definition.meta().name().isBlank()
            ? definition.meta().name()
            : fileNameFromPath(pathForLayout);
    primaryStage.setTitle(title);
    primaryStage.setScene(gameScene);

    engine.start();
  }

  private static VBox createActionPanel() {
    VBox actionPanel = new VBox(12);
    actionPanel.setAlignment(Pos.TOP_CENTER);
    actionPanel.setFillWidth(true);
    actionPanel.setPadding(new Insets(14, 12, 14, 12));
    actionPanel.getStyleClass().add("action-panel");
    return actionPanel;
  }

  private Button createBackToSplashButton() {
    String label = uiText.containsKey("game.backButton")
        ? uiText.getString("game.backButton")
        : "Back";
    Button backButton = new Button(label);
    backButton.getStyleClass().addAll("action-btn", "btn-active");
    backButton.setOnAction(e -> exitFromGameToSplash());
    return backButton;
  }

  /**
   * Leaves an active authored game: pushes the latest chip balance for signed-in users, then
   * returns to the splash screen.
   */
  private void exitFromGameToSplash() {
    authoredRoundEndOverlayKey = null;
    if (activeAuthoredGameView != null) {
      activeAuthoredGameView.getTableRoundEndPopup().hide();
      activeAuthoredGameView = null;
    }
    final GameplaySession session = activeGameplaySession;
    final String playerId = activeGamePlayerId;
    activeGameplaySession = null;
    activeGamePlayerId = null;

    PlayerState ps = null;
    if (session != null && !(session instanceof RemoteGameplaySession)) {
      try {
        ps = session.gameState().player(playerId);
      } catch (RuntimeException ignored) {
      }
    }
    if (session != null) {
      session.closeSession();
    }

    if (ps != null && !accountSession.isGuest() && accountSession.token() != null) {
      long bal = Math.max(0L, ps.balance());
      CompletableFuture.runAsync(
          () -> {
            try {
              MeResponse me =
                  apiClient.patchMe(
                      accountSession.token(), new PatchMeRequest(null, null, bal));
              Platform.runLater(
                  () -> {
                    accountSession = accountSession.withProfile(me);
                    showSplashInternal();
                  });
            } catch (ApiException ex) {
              LOG.log(Level.FINE, "Could not sync chips: " + ex.getMessage());
              Platform.runLater(this::showSplashInternal);
            }
          });
      return;
    }
    showSplashInternal();
  }

  private void openJoinMultiplayerRoomDialog() {
    Dialog<ButtonType> dialog = new Dialog<>();
    dialog.setTitle(uiText.getString("multiplayer.joinTitle"));
    dialog.initOwner(primaryStage);
    DialogPane pane = dialog.getDialogPane();
    pane.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
    GridPane grid = new GridPane();
    grid.setHgap(10);
    grid.setVgap(10);
    TextField roomField = new TextField();
    roomField.setPromptText(uiText.getString("multiplayer.joinRoomIdPrompt"));
    TextField nameField = new TextField();
    if (!accountSession.isGuest()) {
      nameField.setText(accountSession.email());
    }
    nameField.setPromptText(uiText.getString("network.poker.namePrompt"));
    grid.add(new Label(uiText.getString("multiplayer.joinRoomIdPrompt")), 0, 0);
    grid.add(roomField, 1, 0);
    grid.add(new Label(uiText.getString("network.poker.namePrompt")), 0, 1);
    grid.add(nameField, 1, 1);
    pane.setContent(grid);
    styleDialog(dialog);
    Optional<ButtonType> result = dialog.showAndWait();
    if (result.isPresent() && result.get() == ButtonType.OK) {
      String room = roomField.getText().trim();
      String name = nameField.getText().trim();
      if (!room.isEmpty() && !name.isEmpty()) {
        showNetworkGame(room, name, null);
      }
    }
  }

  private void openCreateMultiplayerRoomDialog() {
    Dialog<ButtonType> dialog = new Dialog<>();
    dialog.setTitle(uiText.getString("multiplayer.createTitle"));
    dialog.initOwner(primaryStage);
    DialogPane pane = dialog.getDialogPane();
    pane.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
    GridPane grid = new GridPane();
    grid.setHgap(10);
    grid.setVgap(10);
    int row = 0;

    ToggleGroup gameGroup = new ToggleGroup();
    RadioButton pokerRb = new RadioButton(uiText.getString("multiplayer.game.poker"));
    RadioButton unoRb = new RadioButton(uiText.getString("multiplayer.game.uno"));
    pokerRb.setToggleGroup(gameGroup);
    unoRb.setToggleGroup(gameGroup);
    pokerRb.setSelected(true);
    HBox gameTypeRow = new HBox(16, pokerRb, unoRb);
    grid.add(new Label(uiText.getString("multiplayer.gameType")), 0, row);
    grid.add(gameTypeRow, 1, row);
    row++;

    Spinner<Integer> maxPlayers =
        new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(2, 8, 2));
    grid.add(new Label(uiText.getString("multiplayer.maxPlayers")), 0, row);
    grid.add(maxPlayers, 1, row);
    row++;

    Spinner<Integer> smallBlind =
        new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 500, 5));
    Spinner<Integer> bigBlind =
        new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 1000, 10));
    Label smallBlindLabel = new Label(uiText.getString("multiplayer.smallBlind"));
    Label bigBlindLabel = new Label(uiText.getString("multiplayer.bigBlind"));
    grid.add(smallBlindLabel, 0, row);
    grid.add(smallBlind, 1, row);
    row++;
    grid.add(bigBlindLabel, 0, row);
    grid.add(bigBlind, 1, row);
    row++;

    Spinner<Integer> cardsPerPlayer =
        new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 20, 7));
    Label cardsPerLabel = new Label(uiText.getString("multiplayer.cardsPerPlayer"));
    grid.add(cardsPerLabel, 0, row);
    grid.add(cardsPerPlayer, 1, row);
    row++;

    Runnable refreshGameOptions =
        () -> {
          boolean poker = pokerRb.isSelected();
          smallBlindLabel.setVisible(poker);
          smallBlindLabel.setManaged(poker);
          smallBlind.setVisible(poker);
          smallBlind.setManaged(poker);
          bigBlindLabel.setVisible(poker);
          bigBlindLabel.setManaged(poker);
          bigBlind.setVisible(poker);
          bigBlind.setManaged(poker);
          cardsPerLabel.setVisible(!poker);
          cardsPerLabel.setManaged(!poker);
          cardsPerPlayer.setVisible(!poker);
          cardsPerPlayer.setManaged(!poker);
        };
    gameGroup.selectedToggleProperty().addListener((o, a, b) -> refreshGameOptions.run());
    refreshGameOptions.run();

    TextField nameField = new TextField();
    if (!accountSession.isGuest()) {
      nameField.setText(accountSession.email());
    }
    nameField.setPromptText(uiText.getString("network.poker.namePrompt"));
    grid.add(new Label(uiText.getString("multiplayer.displayName")), 0, row);
    grid.add(nameField, 1, row);
    row++;

    TextField roomField = new TextField();
    roomField.setEditable(false);
    roomField.setPromptText(uiText.getString("multiplayer.roomIdAfterCreate"));
    AtomicReference<GameServerClient.CreateRoomResponse> createdRoom = new AtomicReference<>();
    Button requestRoomButton = new Button(uiText.getString("multiplayer.requestRoomOnServer"));
    requestRoomButton.setOnAction(
        e -> {
          requestRoomButton.setDisable(true);
          String gameType = pokerRb.isSelected() ? "poker" : "uno";
          Map<String, Object> params = new LinkedHashMap<>();
          if ("poker".equals(gameType)) {
            params.put("smallBlind", smallBlind.getValue());
            params.put("bigBlind", bigBlind.getValue());
          } else {
            params.put("cardsPerPlayer", cardsPerPlayer.getValue());
          }
          int cap = maxPlayers.getValue();
          CompletableFuture.runAsync(
              () -> {
                try {
                  GameServerClient.CreateRoomResponse res =
                      multiplayerClient.createRoom(gameType, cap, params);
                  createdRoom.set(res);
                  Platform.runLater(
                      () -> {
                        roomField.setText(res.roomId());
                        requestRoomButton.setDisable(false);
                      });
                } catch (ApiException ex) {
                  LOG.log(
                      Level.WARNING,
                      "Create room failed (server {0}): {1}",
                      new Object[] {multiplayerClient.baseUrl(), ex.getMessage()});
                  Platform.runLater(
                      () -> {
                        requestRoomButton.setDisable(false);
                        Alert err =
                            new Alert(
                                Alert.AlertType.ERROR,
                                uiText.getString("network.poker.createRoomFailedDetail")
                                    + "\n\n"
                                    + multiplayerClient.baseUrl()
                                    + "\n\n"
                                    + ex.getMessage());
                        err.setHeaderText(uiText.getString("network.poker.createRoomFailed"));
                        styleDialog(err);
                        err.showAndWait();
                      });
                } catch (RuntimeException ex) {
                  LOG.log(Level.WARNING, "Create room failed", ex);
                  Platform.runLater(
                      () -> {
                        requestRoomButton.setDisable(false);
                        Alert err =
                            new Alert(
                                Alert.AlertType.ERROR,
                                ex.getMessage() != null ? ex.getMessage() : ex.toString());
                        err.setHeaderText(uiText.getString("network.poker.createRoomFailed"));
                        styleDialog(err);
                        err.showAndWait();
                      });
                }
              });
        });
    grid.add(new Label(uiText.getString("multiplayer.roomIdLabel")), 0, row);
    HBox roomRow = new HBox(8, roomField, requestRoomButton);
    grid.add(roomRow, 1, row);

    pane.setContent(grid);
    styleDialog(dialog);
    Optional<ButtonType> result = dialog.showAndWait();
    if (result.isPresent() && result.get() == ButtonType.OK) {
      String room = roomField.getText().trim();
      String name = nameField.getText().trim();
      if (name.isEmpty()) {
        return;
      }
      if (room.isEmpty() || createdRoom.get() == null) {
        Alert needRoom =
            new Alert(
                Alert.AlertType.INFORMATION, uiText.getString("multiplayer.needRoomFirstDetail"));
        needRoom.setHeaderText(uiText.getString("multiplayer.needRoomFirst"));
        styleDialog(needRoom);
        needRoom.showAndWait();
        return;
      }
      showNetworkGame(room, name, createdRoom.get());
    }
  }

  private void showNetworkGame(
      String roomId, String displayName, GameServerClient.CreateRoomResponse createdRoomMeta) {
    try {
      chipBetting.reset();
      GameDefinition preloaded = null;
      String gameTypeHint = "poker";
      if (createdRoomMeta != null) {
        gameTypeHint = createdRoomMeta.gameType();
        preloaded = NetworkGameDefinitions.load(createdRoomMeta.gameType());
      }
      String token = accountSession.isGuest() ? null : accountSession.token();
      URI wsUri = URI.create(ClientSettings.serverWebSocketBaseUrl() + "/ws/game/" + roomId);
      RemoteGameplaySession session =
          new RemoteGameplaySession(
              preloaded,
              wsUri,
              token,
              displayName,
              gameTypeHint,
              msg -> Platform.runLater(() -> handleRemoteSessionDisconnect(msg)),
              Platform::runLater);
      activeGameplaySession = session;
      StackPane tableHolder = new StackPane();
      Label waitLabel = new Label(uiText.getString("multiplayer.waitingInLobby"));
      waitLabel.getStyleClass().add("splash-subtitle");
      tableHolder.getChildren().add(waitLabel);

      VBox actionPanel = createActionPanel();
      Button backButton = createBackToSplashButton();

      GameView gameView = new GameView(tableHolder, actionPanel, backButton, uiText);
      activeAuthoredGameView = gameView;

      Label lobbyStatusLabel = new Label(uiText.getString("multiplayer.connecting"));
      lobbyStatusLabel.getStyleClass().add("splash-subtitle");
      session.addLobbyListener(
          (JsonObject lobby) -> {
            int cur = lobby.get("currentPlayers").getAsInt();
            int max = lobby.get("maxPlayers").getAsInt();
            lobbyStatusLabel.setText(
                String.format(uiText.getString("multiplayer.lobbyStatus"), cur, max));
          });

      TextField roomIdField = new TextField(roomId);
      roomIdField.setEditable(false);
      roomIdField.setPrefWidth(280);
      Button copyRoomId = new Button(uiText.getString("multiplayer.copyRoomId"));
      copyRoomId.setOnAction(
          e -> {
            Clipboard cb = Clipboard.getSystemClipboard();
            ClipboardContent content = new ClipboardContent();
            content.putString(roomId);
            cb.setContent(content);
          });
      HBox multiplayerBar = new HBox(12);
      multiplayerBar.setAlignment(Pos.CENTER_LEFT);
      multiplayerBar.setPadding(new Insets(8, 12, 8, 12));
      multiplayerBar
          .getChildren()
          .addAll(
              new Label(uiText.getString("multiplayer.roomIdLabel")),
              roomIdField,
              copyRoomId,
              lobbyStatusLabel);

      BorderPane shell = new BorderPane();
      shell.setTop(multiplayerBar);
      shell.setCenter(gameView);

      attachAuthoredGameStateHandling(session, tableHolder, actionPanel, displayName, gameView);
      Scene gameScene = new Scene(shell, SCENE_WIDTH, SCENE_HEIGHT);
      applySharedStyling(gameScene);
      primaryStage.setTitle(uiText.getString("multiplayer.sessionTitle"));
      primaryStage.setScene(gameScene);
      session.start();
    } catch (IOException e) {
      throw new RuntimeException("Network game failed to start", e);
    }
  }

  /**
   * Shows a friendly message when the host server ends the room (e.g. another player left); other
   * codes still use an error dialog.
   *
   * @param code reason string from the server or transport layer
   * @author Brian Chen
   */
  private void handleRemoteSessionDisconnect(String code) {
    String normalized = code == null ? "" : code.trim().toLowerCase(Locale.ROOT);
    boolean roomEndedByPeer =
        "player_left".equals(normalized)
            || GameWire.ROOM_CLOSED.equals(normalized)
            || normalized.contains("room_closed");
    if (roomEndedByPeer) {
      Alert a = new Alert(Alert.AlertType.INFORMATION);
      a.setTitle(uiText.getString("multiplayer.roomEndedTitle"));
      a.setHeaderText(uiText.getString("multiplayer.roomEndedTitle"));
      a.setContentText(uiText.getString("multiplayer.roomEndedDetail"));
      styleDialog(a);
      a.showAndWait();
      exitFromGameToSplash();
      return;
    }
    Alert err = new Alert(Alert.AlertType.ERROR, code != null ? code : "");
    err.setHeaderText(uiText.getString("multiplayer.networkErrorTitle"));
    styleDialog(err);
    err.showAndWait();
  }

  private static Pane createAuthoredTableView(
      String definitionPath,
      AuthoredGameEngine engine,
      String playerName,
      ResourceBundle uiText) {
    if (isPokerAuthoredLayout(definitionPath)) {
      return new PokerTableView(engine.gameState(), CARD_WIDTH, uiText, playerName);
    }
    return new AuthoredTableView(engine.gameState(), CARD_WIDTH, playerName);
  }

  /**
   * Any authored game whose file name starts with {@code poker} (e.g. {@code poker.json},
   * {@code poker_real_ai_heads_up.json}) uses the oval-style {@link PokerTableView}.
   */
  private static boolean isPokerAuthoredLayout(String definitionPath) {
    String name = Path.of(definitionPath).getFileName().toString().toLowerCase(Locale.ROOT);
    return name.endsWith(".json") && name.startsWith("poker");
  }

  private void attachAuthoredGameStateHandling(
      GameplaySession session,
      Node tableRegion,
      VBox actionPanel,
      String playerName,
      GameView gameView) {
    session.addStateListener(
        gs -> {
          String seatId =
              session instanceof RemoteGameplaySession r
                  ? r.localPlayerId()
                  : playerName;
          if (seatId == null) {
            return;
          }
          activeGamePlayerId = seatId;
          var playerState = gs.player(seatId);
          chipBetting.updateChipState(playerState.balance(), playerState.currentBet());
          if (tableRegion instanceof StackPane sp && session instanceof RemoteGameplaySession r) {
            boolean hasTable =
                sp.getChildren().stream()
                    .anyMatch(
                        n -> n instanceof PokerTableView || n instanceof AuthoredTableView);
            if (!hasTable) {
              if ("poker".equals(r.gameType())) {
                sp.getChildren().setAll(new PokerTableView(gs, CARD_WIDTH, uiText, seatId));
              } else {
                sp.getChildren().setAll(new AuthoredTableView(gs, CARD_WIDTH, seatId));
              }
            } else {
              refreshTableRegion(tableRegion, gs);
            }
          } else {
            refreshTableRegion(tableRegion, gs);
          }
          syncTableRoundEndOverlay(gameView, gs, seatId);
          updateDynamicPanel(session, actionPanel, seatId);
        });
  }

  private static void refreshTableRegion(Node tableRegion, GameState gs) {
    if (tableRegion instanceof PokerTableView ptv) {
      ptv.refresh(gs);
      return;
    }
    if (tableRegion instanceof AuthoredTableView atv) {
      atv.refresh(gs);
      return;
    }
    if (tableRegion instanceof Pane pane) {
      for (Node n : pane.getChildren()) {
        if (n instanceof PokerTableView p) {
          p.refresh(gs);
          return;
        }
        if (n instanceof AuthoredTableView a) {
          a.refresh(gs);
          return;
        }
      }
    }
  }

  private void syncTableRoundEndOverlay(GameView gameView, GameState gs, String playerName) {
    TableRoundEndPopup overlay = gameView.getTableRoundEndPopup();
    String r = gs.roundResults().get(playerName);
    if (r == null) {
      if (!overlay.isAwaitingUserDismiss()) {
        authoredRoundEndOverlayKey = null;
        overlay.hide();
      }
      return;
    }
    if (!overlay.supportsResultToken(r)) {
      if (!overlay.isAwaitingUserDismiss()) {
        authoredRoundEndOverlayKey = null;
        overlay.hide();
      }
      return;
    }
    String key = playerName + "|" + r;
    if (key.equals(authoredRoundEndOverlayKey) && overlay.isAwaitingUserDismiss()) {
      return;
    }
    authoredRoundEndOverlayKey = key;
    overlay.showResult(r);
  }

  /** Called when the human commits an engine action from the rail (next round) or equivalent. */
  private void dismissRoundEndOverlayAfterPlayerChoice() {
    authoredRoundEndOverlayKey = null;
    if (activeAuthoredGameView != null) {
      activeAuthoredGameView.getTableRoundEndPopup().hide();
    }
  }

  private void configureEngineDelays(AuthoredGameEngine engine) {
    engine.setPhaseTransitionScheduler((phaseName, startPhase) -> {
      long delay = "resolution".equals(phaseName) ? 350L
          : "cleanup".equals(phaseName) ? 900L : 0L;
      if (delay > 0) {
        PauseTransition pause = new PauseTransition(Duration.millis(delay));
        pause.setOnFinished(e -> startPhase.run());
        pause.play();
      } else {
        startPhase.run();
      }
    });

    engine.setActionDelayScheduler(continuation -> {
      PauseTransition pause = new PauseTransition(Duration.millis(220));
      pause.setOnFinished(e -> continuation.run());
      pause.play();
    });

    engine.setAiDecisionExecutor(
        (decide, apply) ->
            aiDecisionExecutorService.execute(
                () -> {
                  AIDecisionResult result = decide.get();
                  Platform.runLater(() -> apply.accept(result));
                }));
  }

  private GameDefinition getDefinitionFromPath(String definitionPath) throws IOException {
    GameDefinitionLoader loader = new GameDefinitionLoader();
    Path path = ResourcePaths.resolveDataPrefixPath(definitionPath);
    GameDefinition def = loader.load(path);
    new GameValidator().validateAndLog(LOG, definitionPath, def);
    return def;
  }

  private static String fileNameFromPath(String definitionPath) {
    return Path.of(definitionPath).getFileName().toString();
  }

  @SuppressWarnings("unchecked")
  private void updateDynamicPanel(GameplaySession session, VBox actionPanel, String playerId) {
    actionPanel.getChildren().clear();

    if (session instanceof RemoteGameplaySession r && !r.hasRenderableState()) {
      return;
    }

    if (!session.isAwaitingInput()) {
      return;
    }

    String pending = session.pendingPlayerId();
    if (!playerId.equals(pending)) {
      if (pending != null) {
        PlayerState ps = session.gameState().players().get(pending);
        if (ps != null && AIPlayerHandler.isAIPlayer(ps.type())) {
          showAiThinking(actionPanel);
        }
      }
      return;
    }

    List<String> actions = session.allowedActions();
    if (actions == null || actions.isEmpty()) {
      return;
    }

    Map<String, Object> inputsMeta = session.pendingActionInputs();

    List<String> plainActions = new ArrayList<>();
    List<String> chipActions = new ArrayList<>();

    for (String actionName : actions) {
      List<Map<String, Object>> inputs = null;
      if (inputsMeta != null && inputsMeta.containsKey(actionName)) {
        inputs = (List<Map<String, Object>>) inputsMeta.get(actionName);
      }
      if (inputs != null && ChipBettingPanel.hasNumberInput(inputs)) {
        chipActions.add(actionName);
      } else {
        plainActions.add(actionName);
      }
    }

    if (!plainActions.isEmpty()) {
      double colW = ChipBettingPanel.ACTION_COLUMN_WIDTH_PX;
      VBox buttonColumn = new VBox(8);
      buttonColumn.setAlignment(Pos.TOP_CENTER);
      buttonColumn.setFillWidth(true);
      buttonColumn.setMinWidth(colW);
      buttonColumn.setPrefWidth(colW);
      buttonColumn.setMaxWidth(colW);
      for (String actionName : plainActions) {
        List<Map<String, Object>> inputs = null;
        if (inputsMeta != null && inputsMeta.containsKey(actionName)) {
          inputs = (List<Map<String, Object>>) inputsMeta.get(actionName);
        }
        Button btn = new Button(formatActionLabel(actionName));
        btn.getStyleClass().addAll("action-btn", "btn-active");
        btn.setMinWidth(colW);
        btn.setPrefWidth(colW);
        btn.setMaxWidth(colW);
        btn.setMinHeight(36);

        List<Map<String, Object>> dialogInputs = inputs;
        btn.setOnAction(e -> {
          if ("exit".equals(actionName)) {
            exitFromGameToSplash();
            return;
          }
          if (dialogInputs != null) {
            handleActionWithDialogs(session, actionName, dialogInputs);
          } else {
            session.handleAction(actionName, null);
            dismissRoundEndOverlayAfterPlayerChoice();
          }
        });

        buttonColumn.getChildren().add(btn);
      }
      if (session instanceof AuthoredGameEngine localEngine) {
        Button adviceBtn = createAskAIButton(localEngine, playerId, colW);
        buttonColumn.getChildren().add(adviceBtn);
      }
      actionPanel.getChildren().add(buttonColumn);
    }

    for (String actionName : chipActions) {
      List<Map<String, Object>> inputs =
          (List<Map<String, Object>>) inputsMeta.get(actionName);
      Node chipPanel =
          ChipBettingPanel.build(
              session,
              chipBetting,
              uiText,
              primaryStage,
              actionName,
              inputs,
              this::formatActionLabel,
              this::dismissRoundEndOverlayAfterPlayerChoice);
      VBox.setMargin(chipPanel, new Insets(10, 0, 0, 0));
      actionPanel.getChildren().add(chipPanel);
    }
  }

  private void showAiThinking(VBox actionPanel) {
    ProgressIndicator indicator = new ProgressIndicator();
    indicator.setPrefSize(28, 28);
    Label label = new Label(uiText.getString("ai.thinking"));
    HBox row = new HBox(10, indicator, label);
    row.setAlignment(Pos.CENTER);
    actionPanel.getChildren().add(row);
  }

  private Button createAskAIButton(AuthoredGameEngine engine, String playerId, double width) {
    Button adviceBtn = new Button("Ask AI");
    adviceBtn.getStyleClass().addAll("action-btn", "btn-active");
    adviceBtn.setMinWidth(width);
    adviceBtn.setPrefWidth(width);
    adviceBtn.setMaxWidth(width);
    adviceBtn.setMinHeight(36);
    adviceBtn.setDisable(adviceRequestInFlight);
    VBox.setMargin(adviceBtn, new Insets(8, 0, 0, 0));
    adviceBtn.setOnAction(e -> requestLLMAdvice(engine, playerId, adviceBtn));
    return adviceBtn;
  }

  private void requestLLMAdvice(AuthoredGameEngine engine, String playerId, Button triggerButton) {
    if (adviceRequestInFlight || !engine.isAwaitingInput() || !playerId.equals(engine.pendingPlayerId())) {
      return;
    }
    List<String> legalActions = engine.allowedActions();
    if (legalActions == null || legalActions.isEmpty()) {
      return;
    }

    adviceRequestInFlight = true;
    triggerButton.setDisable(true);
    triggerButton.setText("AI...");

    aiDecisionExecutorService.execute(() -> {
      LLMAdviceResult result = engine.requestLLMAdvice(playerId, List.copyOf(legalActions));
      Platform.runLater(() -> {
        adviceRequestInFlight = false;
        triggerButton.setDisable(false);
        triggerButton.setText("Ask AI");
        if (engine.isAwaitingInput() && playerId.equals(engine.pendingPlayerId())) {
          showLLMAdviceDialog(engine, result);
        }
      });
    });
  }

  @SuppressWarnings("unchecked")
  private void showLLMAdviceDialog(AuthoredGameEngine engine, LLMAdviceResult result) {
    String suggestedAction = result.suggestedAction();
    List<String> legalActions = engine.allowedActions();
    boolean canApply = legalActions != null
        && suggestedAction != null
        && legalActions.contains(suggestedAction);

    StringBuilder content = new StringBuilder();
    content.append("Suggested action: ").append(suggestedAction == null ? "unknown" : suggestedAction);
    if (result.actionData().containsKey("raiseAmount")) {
      content.append(" ").append(result.actionData().get("raiseAmount"));
    }
    content.append("\nConfidence: ").append(result.confidence());
    content.append("\n\n").append(result.rationale());

    if (!canApply) {
      Alert info = new Alert(Alert.AlertType.INFORMATION, content.toString(), ButtonType.OK);
      info.setTitle("LLM Advice");
      info.setHeaderText("Suggestion only");
      styleDialog(info);
      info.showAndWait();
      return;
    }

    ButtonType applyChoice = new ButtonType("Apply suggestion");
    ButtonType keepChoice = new ButtonType("Keep choosing");
    Alert confirm = new Alert(
        Alert.AlertType.CONFIRMATION,
        content.toString(),
        applyChoice,
        keepChoice);
    confirm.setTitle("LLM Advice");
    confirm.setHeaderText("Would you like to apply this suggestion?");
    styleDialog(confirm);

    Optional<ButtonType> choice = confirm.showAndWait();
    if (choice.isPresent() && choice.get() == applyChoice) {
      Map<String, Object> data = result.actionData().isEmpty()
          ? null
          : new HashMap<>(result.actionData());

      Map<String, Object> pendingInputs = engine.pendingActionInputs();
      List<Map<String, Object>> inputs = null;
      if (pendingInputs != null && pendingInputs.containsKey(suggestedAction)) {
        inputs = (List<Map<String, Object>>) pendingInputs.get(suggestedAction);
      }

      if (inputs != null && !inputs.isEmpty() && (data == null || data.isEmpty())) {
        handleActionWithDialogs(engine, suggestedAction, inputs);
      } else {
        engine.handleAction(suggestedAction, data);
        dismissRoundEndOverlayAfterPlayerChoice();
      }
    }
  }

  private void handleActionWithDialogs(
      GameplaySession session, String actionName, List<Map<String, Object>> inputs) {
    Map<String, Object> data = new HashMap<>();
    String title = formatActionLabel(actionName);

    for (Map<String, Object> inputDef : inputs) {
      String name = String.valueOf(inputDef.get("name"));
      String type = String.valueOf(inputDef.get("type"));
      String label = inputDef.containsKey("label") ? String.valueOf(inputDef.get("label")) : name;

      if ("card".equals(type)) {
        String zoneId = resolveZone(session, inputDef);
        String filter = inputDef.containsKey("filter")
            ? String.valueOf(inputDef.get("filter")) : null;
        Map<String, String> cardChoices = buildCardChoices(session, zoneId, filter);
        if (cardChoices.isEmpty()) {
          continue;
        }
        List<String> displayNames = new ArrayList<>(cardChoices.keySet());
        Optional<String> result = promptStringChoice(title, label, displayNames);
        if (result.isEmpty()) {
          return;
        }
        data.put(name, cardChoices.get(result.get()));
      } else {
        List<String> choices = resolveInputChoices(session, type);
        if (choices.isEmpty()) {
          continue;
        }
        Optional<String> result = promptStringChoice(title, label, choices);
        if (result.isEmpty()) {
          return;
        }
        data.put(name, result.get());
      }
    }

    session.handleAction(actionName, data);
    dismissRoundEndOverlayAfterPlayerChoice();
  }

  private Optional<String> promptStringChoice(String title, String header, List<String> choices) {
    ChoiceDialog<String> dialog = new ChoiceDialog<>(choices.getFirst(), choices);
    dialog.setTitle(title);
    dialog.setHeaderText(header);
    dialog.setContentText("Choose:");
    styleDialog(dialog);
    return dialog.showAndWait();
  }

  private String resolveZone(GameplaySession session, Map<String, Object> inputDef) {
    String zone = String.valueOf(inputDef.getOrDefault("zone", "hand"));
    String playerId = session.pendingPlayerId();
    zone = zone.replace("$player.id", playerId);
    zone = zone.replace("$currentPlayer", playerId);
    return zone;
  }

  private Map<String, String> buildCardChoices(
      GameplaySession session, String zoneId, String filter) {
    Map<String, String> choices = new LinkedHashMap<>();
    if (!session.gameState().hasZone(zoneId)) {
      return choices;
    }
    GameState gs = session.gameState();
    ExpressionEvaluator eval = session.expressionEvaluator();

    for (var ci : gs.zone(zoneId).cards()) {
      var template = gs.getCardTemplate(ci.cardTypeId());
      if (filter != null && template != null) {
        Object oldSuit = gs.getVariable("_cardSuit");
        Object oldRank = gs.getVariable("_cardRank");
        Object oldColor = gs.getVariable("_cardColor");
        gs.setVariable("_cardSuit", template.suit());
        gs.setVariable("_cardRank", template.rank());
        gs.setVariable("_cardColor", template.color());
        boolean pass = eval.evaluateBoolean(filter);
        gs.setVariable("_cardSuit", oldSuit);
        gs.setVariable("_cardRank", oldRank);
        gs.setVariable("_cardColor", oldColor);
        if (!pass) {
          continue;
        }
      }
      String display = template != null ? template.name() : ci.cardTypeId();
      choices.put(display + " (" + ci.instanceId() + ")", ci.instanceId());
    }
    return choices;
  }

  private List<String> resolveInputChoices(GameplaySession session, String type) {
    return switch (type) {
      case "player" -> session.gameState().turnOrder().stream()
          .filter(id -> !id.equals(session.pendingPlayerId()))
          .toList();
      case "rank" -> session.gameState().definition().cardTypes().values().stream()
          .map(ct -> ct.rank())
          .distinct()
          .toList();
      case "color" -> session.gameState().definition().cardTypes().values().stream()
          .map(ct -> ct.suit())
          .filter(s -> !"Wild".equals(s))
          .distinct()
          .toList();
      default -> List.of();
    };
  }

  private void styleDialog(Dialog<?> dialog) {
    dialog.getDialogPane().getStylesheets().addAll(
        primaryStage.getScene().getStylesheets());
  }

  private String formatActionLabel(String actionName) {
    if ("raise".equalsIgnoreCase(actionName)) {
      return uiText.getString("action.bet");
    }
    String key = "action." + actionName.toLowerCase(Locale.ROOT);
    if (uiText.containsKey(key)) {
      return uiText.getString(key);
    }
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < actionName.length(); i++) {
      char c = actionName.charAt(i);
      if (i == 0) {
        sb.append(Character.toUpperCase(c));
      } else if (Character.isUpperCase(c)) {
        sb.append(' ').append(c);
      } else {
        sb.append(c);
      }
    }
    return sb.toString();
  }
}
