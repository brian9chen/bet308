package oogasalad.view.authoring;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import oogasalad.app.AuthoringSession;
import oogasalad.model.authoring.CardEffect;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.DeckDefinition;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.authoring.GameParameter;
import oogasalad.model.authoring.macro.MacroAuthoringContext;
import oogasalad.model.authoring.Phase;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.PoolDefinition;
import oogasalad.model.authoring.Procedure;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.constants.GameDefaults;
import oogasalad.view.authoring.step.StepEditorContext;
import oogasalad.view.authoring.tutorial.AuthoringTutorial;
import oogasalad.view.authoring.tutorial.AuthoringTutorialController;

/**
 * Main authoring environment view. Contains tabbed panels for each section of a game definition
 * and a toolbar for save/validate/preview actions.
 *
 * <p>All file I/O and validation are delegated to the injected {@link AuthoringSession}; this
 * class is purely responsible for rendering panels and capturing user input.
 *
 * @author Michael Lei
 * @author Andrew Li
 * @author Lydia Jung
 */
public class AuthoringView extends VBox {

  private static final int LIVE_PREVIEW_DEBOUNCE_MS = 450;
  private static final double EDITOR_SPLIT_POSITION = 0.62;
  private static final int VALIDATION_STRIP_MAX_WIDTH = 440;
  private static final int GAME_SWITCHER_PREF_WIDTH = 220;
  private static final int TOOLBAR_HGAP = 10;
  private static final int TOOLBAR_PAD_V = 10;
  private static final int TOOLBAR_PAD_H = 16;
  private static final String STATUS_OK_COLOR = "#1b5e20";
  private static final String STATUS_ERROR_COLOR = "#b71c1c";
  private static final String STATUS_WARN_COLOR = "#e65100";

  private final AuthoringSession session;
  private final ResourceBundle uiText;
  private final MetaPanel metaPanel;
  private final TableCanvasPanel tableCanvasPanel;
  private final PlayerPanel playerPanel;
  private final ParamPanel paramPanel;
  private final PoolPanel poolPanel;
  private final CardEffectsPanel cardEffectsPanel;
  private final PhaseTimelinePanel phaseTimelinePanel;
  private final Consumer<String> onPlayGame;
  private final BiConsumer<GameDefinition, Path> onQuickPlay;
  private final PauseTransition debounceRefresh;
  private final LivePreviewPanel livePreviewPanel;
  private final ComboBox<String> gameSwitcher = new ComboBox<>();
  private boolean suppressSwitcherEvent;

  private final Label validationStrip = new Label();
  private final AuthoringTutorialController tutorialController;

  /**
   * Minimal constructor used in headless / test contexts (no live preview).
   */
  public AuthoringView(Consumer<String> onPlayGame, Runnable onBack, AuthoringSession session) {
    this(null, ResourceBundle.getBundle("i18n.English"), onPlayGame, null, onBack, session);
  }

  /**
   * Full constructor with docked live preview, debounced refresh, and quick-play from an
   * in-memory definition.
   */
  public AuthoringView(
      Stage primaryStage,
      ResourceBundle uiText,
      Consumer<String> onPlayGame,
      BiConsumer<GameDefinition, Path> onQuickPlay,
      Runnable onBack,
      AuthoringSession session) {
    this.session = session;
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.tutorialController = new AuthoringTutorialController(this.uiText);
    this.onPlayGame = onPlayGame;
    this.onQuickPlay = onQuickPlay;
    this.metaPanel = new MetaPanel();
    this.tableCanvasPanel = new TableCanvasPanel();
    this.playerPanel = new PlayerPanel();
    this.paramPanel = new ParamPanel();
    this.poolPanel = new PoolPanel();
    this.cardEffectsPanel = new CardEffectsPanel();
    this.cardEffectsPanel.setRankSupplier(tableCanvasPanel::getDiscoveredRanks);
    this.phaseTimelinePanel = new PhaseTimelinePanel();
    this.phaseTimelinePanel.setBaseContextSupplier(this::buildEditorContext);
    this.phaseTimelinePanel.setMacroContextSupplier(this::buildMacroAuthoringContext);
    this.playerPanel.setMacroContextSupplier(this::buildMacroAuthoringContext);

    Runnable markDirtyAndRefresh = this::scheduleDebouncedRefresh;
    this.phaseTimelinePanel.setOnPhaseOrderMutated(markDirtyAndRefresh);
    this.phaseTimelinePanel.setOnStepsMutated(markDirtyAndRefresh);

    metaPanel.installMacros(markDirtyAndRefresh);
    tableCanvasPanel.installMacros(markDirtyAndRefresh);
    playerPanel.installMacros(markDirtyAndRefresh);
    paramPanel.installMacros(markDirtyAndRefresh);
    poolPanel.installMacros(markDirtyAndRefresh);
    cardEffectsPanel.installMacros(markDirtyAndRefresh);

    if (primaryStage != null && uiText != null && onQuickPlay != null) {
      this.livePreviewPanel =
          new LivePreviewPanel(
              primaryStage, uiText, this::buildDefinition, session::resolveLayoutHint, onQuickPlay);
      this.debounceRefresh = new PauseTransition(Duration.millis(LIVE_PREVIEW_DEBOUNCE_MS));
      this.debounceRefresh.setOnFinished(e -> refreshLivePreviewAfterLoad());
    } else {
      this.livePreviewPanel = null;
      this.debounceRefresh = null;
    }

    getStyleClass().add("authoring-root");
    setSpacing(0);

    HBox toolbar = buildToolbar(onBack);
    TabPane tabs = buildTabs();
    VBox.setVgrow(tabs, Priority.ALWAYS);

    if (livePreviewPanel != null) {
      SplitPane split = new SplitPane();
      split.getItems().addAll(tabs, livePreviewPanel);
      split.setDividerPositions(EDITOR_SPLIT_POSITION);
      VBox.setVgrow(split, Priority.ALWAYS);
      getChildren().addAll(toolbar, split);
    } else {
      getChildren().addAll(toolbar, tabs);
    }

    validationStrip.setMaxWidth(VALIDATION_STRIP_MAX_WIDTH);
    validationStrip.setWrapText(true);
    sceneProperty()
        .addListener(
            (obs, oldScene, newScene) -> {
              if (newScene != null) {
                newScene
                    .getAccelerators()
                    .put(
                        new KeyCodeCombination(KeyCode.S, KeyCombination.SHORTCUT_DOWN),
                        () -> performSave(false));
              }
            });
    tutorialController.attach(this);
    refreshLivePreviewAfterLoad();
  }

  private void scheduleDebouncedRefresh() {
    if (debounceRefresh == null) {
      return;
    }
    debounceRefresh.stop();
    debounceRefresh.playFromStart();
  }

  private void refreshLivePreviewAfterLoad() {
    refreshValidationStrip();
    if (livePreviewPanel != null) {
      livePreviewPanel.rebuildFromEditor();
    }
  }

  /**
   * Loads an existing game definition for editing and records {@code file} as the current save
   * target.
   */
  public void loadDefinition(GameDefinition def, Path file) {
    session.setCurrentFile(file);
    afterLoad(def);
  }

  /**
   * Loads a game definition as a template. All panels are populated but no current file is set,
   * so saves will create a new file rather than overwrite the original.
   */
  public void loadAsTemplate(GameDefinition def) {
    session.clearCurrentFile();
    afterLoad(def);
  }

  /**
   * Assembles the current panel state into a {@link GameDefinition}. Card-type synthesis is
   * delegated to the session to avoid direct filesystem access from the view.
   */
  public GameDefinition buildDefinition() {
    GameMeta meta = metaPanel.build();
    Map<String, DeckDefinition> decks = tableCanvasPanel.buildDecks();
    String deckSource = tableCanvasPanel.buildDeckSource();
    Map<String, List<Integer>> rankValues = tableCanvasPanel.buildRankValues();
    Map<String, ZoneDefinition> zones = tableCanvasPanel.buildZones();
    Map<String, PlayerDefinition> players = playerPanel.buildPlayers();
    PlayerDefinition template = playerPanel.buildTemplate();
    Map<String, GameParameter> params = paramPanel.build();
    Map<String, PoolDefinition> pools = poolPanel.build();
    Map<String, CardEffect> cardEffects = cardEffectsPanel.build();
    List<String> phaseOrder = phaseTimelinePanel.buildPhaseOrder();
    Map<String, Phase> phases = phaseTimelinePanel.buildPhases();
    Map<String, Procedure> procedures = phaseTimelinePanel.buildProcedures();

    Map<String, CardTemplate> cardTypes =
        new LinkedHashMap<>(session.synthesizeCardTypes(deckSource, rankValues));

    return new GameDefinition(
        cardTypes, decks, zones, players, template, params, phaseOrder, phases,
        cardEffects, null, null, procedures, meta, pools, deckSource, rankValues,
        tableCanvasPanel.buildAuthoringZoneLayout());
  }

  private void afterLoad(GameDefinition def) {
    populatePanels(def);
    syncSwitcherSelection();
    refreshLivePreviewAfterLoad();
  }

  private void populatePanels(GameDefinition def) {
    metaPanel.load(def.meta());
    tableCanvasPanel.load(
        def.zones(),
        def.decks(),
        def.deckSource(),
        def.rankValues(),
        def.authoringZoneLayout());
    playerPanel.load(def.players(), def.playerTemplate());
    paramPanel.load(def.params());
    poolPanel.load(def.pools());
    cardEffectsPanel.load(def.cardEffects());
    phaseTimelinePanel.load(def.phaseOrder(), def.phases(), def.procedures());
  }

  private void loadBlankGame() {
    session.clearCurrentFile();
    metaPanel.load(new GameMeta(t("authoring.newGameName"), "", GameDefaults.MIN_PLAYERS,
        GameDefaults.DEFAULT_MAX_PLAYERS, "general", null));
    tableCanvasPanel.load(Map.of(), Map.of(), null, Map.of(), Map.of());
    playerPanel.load(
        Map.of(),
        new PlayerDefinition(null, t("authoring.defaultPlayerName"), "human",
            GameDefaults.DEFAULT_STARTING_BALANCE));
    paramPanel.load(Map.of());
    poolPanel.load(Map.of());
    cardEffectsPanel.load(Map.of());
    phaseTimelinePanel.load(List.of(), Map.of(), Map.of());
    syncSwitcherSelection();
    refreshLivePreviewAfterLoad();
  }

  private void syncSwitcherSelection() {
    suppressSwitcherEvent = true;
    try {
      Path cf = session.getCurrentFile();
      if (cf != null) {
        String filename = cf.getFileName().toString();
        if (gameSwitcher.getItems().contains(filename)) {
          gameSwitcher.setValue(filename);
        }
      } else {
        gameSwitcher.setValue(newGameLabel());
      }
    } finally {
      suppressSwitcherEvent = false;
    }
  }

  private HBox buildToolbar(Runnable onBack) {
    Button backBtn = new Button(t("authoring.toolbar.back"));
    backBtn.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");
    backBtn.setOnAction(e -> onBack.run());
    AuthoringTutorial.register(backBtn, "authoring.tutorial.toolbar.back");

    populateGameSwitcher();
    gameSwitcher.getStyleClass().add("game-switcher");
    gameSwitcher.setPrefWidth(GAME_SWITCHER_PREF_WIDTH);
    gameSwitcher.setCellFactory(_ -> new ListCell<>() {
      @Override
      protected void updateItem(String item, boolean empty) {
        super.updateItem(item, empty);
        if (empty || item == null) {
          setText(null);
        } else if (newGameLabel().equals(item)) {
          setText(item);
          setStyle("-fx-font-style: italic;");
        } else {
          setText(item);
          setStyle("");
        }
      }
    });
    gameSwitcher.setOnAction(e -> onSwitcherChanged());

    Button refreshBtn = new Button("\u21BB");
    refreshBtn.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");
    refreshBtn.setOnAction(e -> populateGameSwitcher());
    AuthoringTutorial.register(refreshBtn, "authoring.tutorial.toolbar.refreshList");

    ToggleButton tutorialToggle = new ToggleButton(t("authoring.toolbar.tutorial"));
    tutorialToggle
        .getStyleClass()
        .addAll("action-btn", "authoring-toolbar-btn", "authoring-tutorial-toggle");
    tutorialToggle
        .selectedProperty()
        .bindBidirectional(tutorialController.enabledProperty());
    Tooltip.install(
        tutorialToggle, new Tooltip(t("authoring.toolbar.tutorialTooltip")));
    AuthoringTutorial.register(
        tutorialToggle, "authoring.tutorial.toolbar.tutorialToggle");

    Region spacer = new Region();
    HBox.setHgrow(spacer, Priority.ALWAYS);

    Button validateBtn = new Button(t("authoring.toolbar.validate"));
    validateBtn.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");
    validateBtn.setOnAction(e -> runValidation());
    AuthoringTutorial.register(validateBtn, "authoring.tutorial.toolbar.validate");

    validationStrip.getStyleClass().add("authoring-validation-strip");
    AuthoringTutorial.register(validationStrip, "authoring.tutorial.toolbar.validationStrip");

    Button saveBtn = new Button(t("authoring.toolbar.save"));
    saveBtn.getStyleClass().addAll("action-btn", "btn-place-bet", "authoring-toolbar-btn");
    saveBtn.setOnAction(e -> saveGame());
    Tooltip.install(
        saveBtn,
        new Tooltip(
            t("authoring.toolbar.saveTooltip")));
    AuthoringTutorial.register(saveBtn, "authoring.tutorial.toolbar.save");

    Button playBtn = buildPlayButton();
    AuthoringTutorial.register(playBtn, "authoring.tutorial.toolbar.play");

    HBox toolbar = new HBox(TOOLBAR_HGAP,
        backBtn,
        gameSwitcher,
        refreshBtn,
        tutorialToggle,
        spacer,
        validateBtn,
        validationStrip,
        saveBtn,
        playBtn);
    toolbar.setAlignment(Pos.CENTER_LEFT);
    toolbar.setPadding(new Insets(TOOLBAR_PAD_V, TOOLBAR_PAD_H, TOOLBAR_PAD_V, TOOLBAR_PAD_H));
    toolbar.getStyleClass().add("authoring-toolbar");
    return toolbar;
  }

  private Button buildPlayButton() {
    Button playBtn = new Button(t("authoring.toolbar.play"));
    playBtn.getStyleClass().addAll("action-btn", "btn-active", "authoring-toolbar-btn");
    playBtn.setOnAction(e -> handlePlayClicked());
    return playBtn;
  }

  private void handlePlayClicked() {
    GameDefinition def = buildDefinition();
    List<String> issues = session.validate(def);
    if (session.hasErrors(issues)) {
      showAlert(Alert.AlertType.WARNING, t("authoring.play.cannotPlayTitle"),
          String.join("\n", issues));
      return;
    }
    Path cf = session.getCurrentFile();
    if (cf != null) {
      saveGame();
      onPlayGame.accept(cf.toString());
    } else if (onQuickPlay != null) {
      onQuickPlay.accept(def, session.resolveLayoutHint());
    } else {
      showAlert(
          Alert.AlertType.INFORMATION,
          t("authoring.play.saveRequiredTitle"),
          t("authoring.play.saveRequiredBody"));
    }
  }

  private void populateGameSwitcher() {
    String previousSelection = gameSwitcher.getValue();
    suppressSwitcherEvent = true;
    try {
      gameSwitcher.getItems().clear();
      gameSwitcher.getItems().add(newGameLabel());
      gameSwitcher.getItems().addAll(session.discoverGameFiles());
      Path cf = session.getCurrentFile();
      String currentFilename = cf != null ? cf.getFileName().toString() : null;
      if (previousSelection != null && gameSwitcher.getItems().contains(previousSelection)) {
        gameSwitcher.setValue(previousSelection);
      } else if (currentFilename != null && gameSwitcher.getItems().contains(currentFilename)) {
        gameSwitcher.setValue(currentFilename);
      }
    } finally {
      suppressSwitcherEvent = false;
    }
  }

  private void onSwitcherChanged() {
    if (suppressSwitcherEvent) {
      return;
    }
    String selected = gameSwitcher.getValue();
    if (selected == null) {
      return;
    }
    if (!promptSaveIfNeeded()) {
      syncSwitcherSelection();
      return;
    }
    if (newGameLabel().equals(selected)) {
      loadBlankGame();
    } else {
      loadSelectedGame(selected);
    }
  }

  private void loadSelectedGame(String filename) {
    try {
      GameDefinition def = session.loadByName(filename);
      afterLoad(def);
    } catch (IOException ex) {
      showAlert(
          Alert.AlertType.ERROR,
          t("authoring.loadFailedTitle"),
          t("authoring.loadFailedBody", filename, ex.getMessage()));
    }
  }

  private boolean promptSaveIfNeeded() {
    Path cf = session.getCurrentFile();
    if (cf == null && metaPanel.build().name().isBlank()) {
      return true;
    }
    Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
    confirm.setTitle(t("authoring.switchGame.title"));
    confirm.setHeaderText(t("authoring.switchGame.header"));
    confirm.setContentText(
        cf != null
            ? t("authoring.switchGame.currentFile", cf.getFileName())
            : t("authoring.switchGame.unsaved"));
    ButtonType saveAndSwitch =
        new ButtonType(t("authoring.switchGame.saveAndSwitch"));
    ButtonType switchWithoutSaving =
        new ButtonType(t("authoring.switchGame.switchWithoutSaving"));
    confirm.getButtonTypes().setAll(
        saveAndSwitch,
        switchWithoutSaving,
        ButtonType.CANCEL);
    var result = confirm.showAndWait();
    if (result.isEmpty() || result.get() == ButtonType.CANCEL) {
      return false;
    }
    if (result.get() == saveAndSwitch) {
      saveGame();
    }
    return true;
  }

  private TabPane buildTabs() {
    TabPane tabs = new TabPane();
    tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
    tabs.getStyleClass().add("authoring-tabs");
    tabs.getTabs().addAll(
        makeTab("authoring.tab.gameInfo", metaPanel),
        makeTab("authoring.tab.table", tableCanvasPanel),
        makeTab("authoring.tab.players", playerPanel),
        makeTab("authoring.tab.gameRules", paramPanel),
        makeTab("authoring.tab.pools", poolPanel),
        makeTab("authoring.tab.cardEffects", cardEffectsPanel),
        makeTab("authoring.tab.phasesProcedures", phaseTimelinePanel));
    return tabs;
  }

  private Tab makeTab(String titleBundleKey, javafx.scene.Node content) {
    String title = t(titleBundleKey);
    Tab tab = new Tab();
    Label tabTitle = new Label(title);
    tabTitle.getStyleClass().add("authoring-tab-title");
    AuthoringTutorial.register(tabTitle, tabTutorialKey(titleBundleKey));
    tab.setGraphic(tabTitle);
    tab.setText("");
    tab.setTooltip(new Tooltip(title));
    tab.setContent(content);
    return tab;
  }

  private static String tabTutorialKey(String titleBundleKey) {
    if (titleBundleKey != null && titleBundleKey.startsWith("authoring.tab.")) {
      return titleBundleKey.replace("authoring.tab.", "authoring.tutorial.tab.");
    }
    return "authoring.tutorial.tab.generic";
  }

  private void runValidation() {
    refreshValidationStrip();
    List<String> issues = session.validate(buildDefinition());
    if (issues.isEmpty()) {
      showAlert(
          Alert.AlertType.INFORMATION,
          t("authoring.validation.passedTitle"),
          t("authoring.validation.passedBody"));
    } else {
      showAlert(
          Alert.AlertType.WARNING,
          t("authoring.validation.resultsTitle"),
          String.join("\n", issues));
    }
  }

  private void refreshValidationStrip() {
    List<String> issues = session.validate(buildDefinition());
    long errors = issues.stream().filter(i -> i.startsWith("[ERROR]")).count();
    long warns = issues.stream().filter(i -> i.startsWith("[WARN]")).count();
    if (issues.isEmpty()) {
      validationStrip.setText(t("authoring.validation.ok"));
      validationStrip.setStyle("-fx-text-fill: " + STATUS_OK_COLOR + ";");
    } else {
      validationStrip.setText(
          t("authoring.validation.counts", errors, warns));
      validationStrip.setStyle(
          errors > 0 ? "-fx-text-fill: " + STATUS_ERROR_COLOR + ";"
              : "-fx-text-fill: " + STATUS_WARN_COLOR + ";");
    }
  }

  private void saveGame() {
    performSave(true);
  }

  private void performSave(boolean showSuccessDialog) {
    try {
      GameDefinition def = buildDefinition();
      Path saved = session.save(def);
      populateGameSwitcher();
      syncSwitcherSelection();
      refreshLivePreviewAfterLoad();
      if (showSuccessDialog) {
        showAlert(
            Alert.AlertType.INFORMATION,
            t("authoring.savedTitle"),
            t("authoring.savedBody", saved));
      }
    } catch (IOException ex) {
      showAlert(Alert.AlertType.ERROR, t("authoring.saveFailedTitle"), ex.getMessage());
    }
  }

  private StepEditorContext buildEditorContext() {
    Map<String, ZoneDefinition> zones = tableCanvasPanel.buildZones();
    List<String> allZoneIds = new ArrayList<>(zones.keySet());
    List<String> perPlayerZoneIds = zones.values().stream()
        .filter(ZoneDefinition::perPlayer)
        .map(ZoneDefinition::id)
        .toList();
    return new StepEditorContext(
        allZoneIds,
        perPlayerZoneIds,
        new ArrayList<>(tableCanvasPanel.buildDecks().keySet()),
        new ArrayList<>(poolPanel.build().keySet()),
        new ArrayList<>(playerPanel.buildPlayers().keySet()),
        List.of(),
        List.of(),
        new ArrayList<>(paramPanel.build().keySet()));
  }

  private MacroAuthoringContext buildMacroAuthoringContext() {
    Map<String, ZoneDefinition> zones = tableCanvasPanel.buildZones();
    List<String> zoneIds = new ArrayList<>(zones.keySet());
    List<String> perPlayerZoneIds =
        zones.values().stream()
            .filter(ZoneDefinition::perPlayer)
            .map(ZoneDefinition::id)
            .toList();
    return new MacroAuthoringContext(
        new ArrayList<>(tableCanvasPanel.buildDecks().keySet()),
        zoneIds,
        perPlayerZoneIds,
        new ArrayList<>(poolPanel.build().keySet()),
        new ArrayList<>(playerPanel.buildPlayers().keySet()),
        new ArrayList<>(phaseTimelinePanel.buildPhaseOrder()),
        new ArrayList<>(phaseTimelinePanel.buildProcedures().keySet()));
  }

  private void showAlert(Alert.AlertType type, String title, String content) {
    Alert alert = new Alert(type);
    alert.setTitle(title);
    alert.setHeaderText(null);
    alert.setContentText(content);
    alert.showAndWait();
  }

  private String newGameLabel() {
    return t("authoring.switcher.newGameLabel");
  }

  private String t(String key, Object... args) {
    String pattern = uiText.getString(key);
    return args.length == 0 ? pattern : String.format(pattern, args);
  }
}
