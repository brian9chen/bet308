package oogasalad.view.authoring;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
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
import oogasalad.model.authoring.CardEffect;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.DeckDefinition;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.authoring.GameParameter;
import oogasalad.model.authoring.MacroAuthoringContext;
import oogasalad.model.authoring.Phase;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.PoolDefinition;
import oogasalad.model.authoring.Procedure;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.model.config.GameDefinitionWriter;
import oogasalad.model.config.GameValidator;
import oogasalad.util.ResourcePaths;

/**
 * Main authoring environment view. Contains tabbed panels for each section of a game definition and
 * a toolbar for save/validate/preview actions.
 *
 * @author Michael Lei
 */
public class AuthoringView extends VBox {

  private static final Logger LOG = Logger.getLogger(AuthoringView.class.getName());

  private static final Path GAMES_DIR = ResourcePaths.gamesRoot();
  private static final String NEW_GAME_LABEL = "[ + New Game ]";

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
  private Path currentFile;
  private boolean suppressSwitcherEvent;
  /** True after phase reorder or step edits until the next successful save or full reload. */
  private boolean definitionDirty;

  private final Label validationStrip = new Label();

  public AuthoringView(Consumer<String> onPlayGame, Runnable onBack) {
    this(null, null, onPlayGame, null, onBack);
  }

  /**
   * Authoring with docked live preview, debounced refresh, and quick play from an in-memory
   * definition.
   */
  public AuthoringView(
      Stage primaryStage,
      ResourceBundle uiText,
      Consumer<String> onPlayGame,
      BiConsumer<GameDefinition, Path> onQuickPlay,
      Runnable onBack) {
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

    Runnable markDirtyAndRefresh =
        () -> {
          definitionDirty = true;
          scheduleDebouncedRefresh();
        };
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
              primaryStage, uiText, this::buildDefinition, this::currentLayoutHint, onQuickPlay);
      this.debounceRefresh = new PauseTransition(Duration.millis(450));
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
      split.setDividerPositions(0.62);
      VBox.setVgrow(split, Priority.ALWAYS);
      getChildren().addAll(toolbar, split);
    } else {
      getChildren().addAll(toolbar, tabs);
    }

    validationStrip.setMaxWidth(440);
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
    refreshLivePreviewAfterLoad();
  }

  private Path currentLayoutHint() {
    return currentFile != null ? currentFile : GAMES_DIR.resolve("unsaved_game.json");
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
   * Loads an existing game definition for editing.
   */
  public void loadDefinition(GameDefinition def, Path file) {
    this.currentFile = file;
    populatePanels(def);
    syncSwitcherSelection();
    refreshLivePreviewAfterLoad();
  }

  /**
   * Loads a game definition as a template for a new game. All panels are populated from the
   * definition but {@code currentFile} remains null so saves create a new file instead of
   * overwriting the original template.
   */
  public void loadAsTemplate(GameDefinition def) {
    this.currentFile = null;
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
    definitionDirty = false;
  }

  private void loadGameFile(Path file) {
    try {
      GameDefinitionLoader loader = new GameDefinitionLoader();
      GameDefinition def = loader.load(file);
      new GameValidator().validateAndLog(LOG, file.toString(), def);
      loadDefinition(def, file);
    } catch (IOException ex) {
      showAlert(Alert.AlertType.ERROR, "Load Failed",
          "Could not load " + file.getFileName() + ":\n" + ex.getMessage());
    }
  }

  private void loadBlankGame() {
    currentFile = null;
    metaPanel.load(new GameMeta("New Game", "", 2, 8, "general", null));
    tableCanvasPanel.load(Map.of(), Map.of(), null, Map.of(), Map.of());
    playerPanel.load(Map.of(), new oogasalad.model.authoring.PlayerDefinition(
        null, "Player", "human", 1000));
    paramPanel.load(Map.of());
    poolPanel.load(Map.of());
    cardEffectsPanel.load(Map.of());
    phaseTimelinePanel.load(List.of(), Map.of(), Map.of());
    definitionDirty = false;

    syncSwitcherSelection();
    refreshLivePreviewAfterLoad();
  }

  private void syncSwitcherSelection() {
    suppressSwitcherEvent = true;
    try {
      if (currentFile != null) {
        String filename = currentFile.getFileName().toString();
        if (gameSwitcher.getItems().contains(filename)) {
          gameSwitcher.setValue(filename);
        }
      } else {
        gameSwitcher.setValue(NEW_GAME_LABEL);
      }
    } finally {
      suppressSwitcherEvent = false;
    }
  }

  /**
   * Assembles the current panel state into a {@link GameDefinition}.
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

    Path baseDir = currentFile != null ? currentFile.getParent() : GAMES_DIR;
    Map<String, CardTemplate> cardTypes = new LinkedHashMap<>();
    try {
      cardTypes.putAll(
          new GameDefinitionLoader()
              .synthesizeCardTypesFromDeckSource(baseDir, deckSource, rankValues));
    } catch (RuntimeException ex) {
      LOG.log(Level.WARNING, "Deck card synthesis failed: {0}", ex.getMessage());
    }

    return new GameDefinition(
        cardTypes, decks, zones, players, template, params, phaseOrder, phases,
        cardEffects, null, null, procedures, meta, pools, deckSource, rankValues,
        tableCanvasPanel.buildAuthoringZoneLayout());
  }

  private HBox buildToolbar(Runnable onBack) {
    Button backBtn = new Button("\u2190 Back");
    backBtn.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");
    backBtn.setOnAction(e -> onBack.run());

    populateGameSwitcher();
    gameSwitcher.getStyleClass().add("game-switcher");
    gameSwitcher.setPrefWidth(220);
    gameSwitcher.setCellFactory(_ -> new ListCell<>() {
      @Override
      protected void updateItem(String item, boolean empty) {
        super.updateItem(item, empty);
        if (empty || item == null) {
          setText(null);
        } else if (NEW_GAME_LABEL.equals(item)) {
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

    Region spacer = new Region();
    HBox.setHgrow(spacer, Priority.ALWAYS);

    Button validateBtn = new Button("Validate");
    validateBtn.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");
    validateBtn.setOnAction(e -> runValidation());

    validationStrip.getStyleClass().add("authoring-validation-strip");

    Button saveBtn = new Button("Save");
    saveBtn.getStyleClass().addAll("action-btn", "btn-place-bet", "authoring-toolbar-btn");
    saveBtn.setOnAction(e -> saveGame());
    Tooltip.install(
        saveBtn, new Tooltip("Save to the current file (Ctrl+S on Windows/Linux, ⌘+S on macOS)"));

    Button playBtn = new Button("\u25B6 Play");
    playBtn.getStyleClass().addAll("action-btn", "btn-active", "authoring-toolbar-btn");
    playBtn.setOnAction(
        e -> {
          GameDefinition def = buildDefinition();
          List<String> issues = new GameValidator().validate(def);
          if (GameValidator.hasErrors(issues)) {
            showAlert(Alert.AlertType.WARNING, "Cannot play", String.join("\n", issues));
            return;
          }
          if (currentFile != null) {
            saveGame();
            onPlayGame.accept(currentFile.toString());
          } else if (onQuickPlay != null) {
            onQuickPlay.accept(def, currentLayoutHint());
          } else {
            showAlert(
                Alert.AlertType.INFORMATION,
                "Save required",
                "Save your game to a file before playing.");
          }
        });

    HBox toolbar = new HBox(10,
        backBtn, gameSwitcher, refreshBtn, spacer, validateBtn, validationStrip, saveBtn, playBtn);
    toolbar.setAlignment(Pos.CENTER_LEFT);
    toolbar.setPadding(new Insets(10, 16, 10, 16));
    toolbar.getStyleClass().add("authoring-toolbar");
    return toolbar;
  }

  private void populateGameSwitcher() {
    String previousSelection = gameSwitcher.getValue();
    suppressSwitcherEvent = true;
    try {
      gameSwitcher.getItems().clear();
      gameSwitcher.getItems().add(NEW_GAME_LABEL);
      gameSwitcher.getItems().addAll(discoverGameFiles());
      if (previousSelection != null && gameSwitcher.getItems().contains(previousSelection)) {
        gameSwitcher.setValue(previousSelection);
      } else if (currentFile != null) {
        String filename = currentFile.getFileName().toString();
        if (gameSwitcher.getItems().contains(filename)) {
          gameSwitcher.setValue(filename);
        }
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

    if (NEW_GAME_LABEL.equals(selected)) {
      loadBlankGame();
    } else {
      Path file = GAMES_DIR.resolve(selected);
      if (Files.exists(file)) {
        loadGameFile(file);
      }
    }
  }

  private boolean promptSaveIfNeeded() {
    if (currentFile == null && metaPanel.build().name().isBlank()) {
      return true;
    }
    Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
    confirm.setTitle("Switch Game");
    confirm.setHeaderText("Save changes before switching?");
    confirm.setContentText(
        currentFile != null ? "Current file: " + currentFile.getFileName() : "Unsaved new game");
    confirm.getButtonTypes().setAll(
        new ButtonType("Save & Switch"),
        new ButtonType("Switch Without Saving"),
        ButtonType.CANCEL);
    var result = confirm.showAndWait();
    if (result.isEmpty() || result.get() == ButtonType.CANCEL) {
      return false;
    }
    if ("Save & Switch".equals(result.get().getText())) {
      saveGame();
    }
    return true;
  }

  private List<String> discoverGameFiles() {
    if (!Files.isDirectory(GAMES_DIR)) {
      return List.of();
    }
    List<String> names = new ArrayList<>();
    try (DirectoryStream<Path> stream = Files.newDirectoryStream(GAMES_DIR, "*.json")) {
      for (Path entry : stream) {
        names.add(entry.getFileName().toString());
      }
    } catch (IOException e) {
      return List.of();
    }
    Collections.sort(names);
    return names;
  }

  private TabPane buildTabs() {
    TabPane tabs = new TabPane();
    tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
    tabs.getStyleClass().add("authoring-tabs");

    tabs.getTabs().addAll(
        makeTab("Game Info", metaPanel),
        makeTab("Table", tableCanvasPanel),
        makeTab("Players", playerPanel),
        makeTab("Game Rules", paramPanel),
        makeTab("Pools", poolPanel),
        makeTab("Card Effects", cardEffectsPanel),
        makeTab("Phases & Procedures", phaseTimelinePanel));

    return tabs;
  }

  private Tab makeTab(String title, javafx.scene.Node content) {
    Tab tab = new Tab(title);
    tab.setContent(content);
    return tab;
  }

  private void runValidation() {
    refreshValidationStrip();
    GameDefinition def = buildDefinition();
    GameValidator validator = new GameValidator();
    List<String> issues = validator.validate(def);
    if (issues.isEmpty()) {
      showAlert(Alert.AlertType.INFORMATION, "Validation Passed",
          "No issues found in the game definition.");
    } else {
      showAlert(Alert.AlertType.WARNING, "Validation Results",
          String.join("\n", issues));
    }
  }

  /**
   * Updates the toolbar strip next to Save with error/warning counts from {@link GameValidator}.
   */
  private void refreshValidationStrip() {
    List<String> issues = new GameValidator().validate(buildDefinition());
    long errors = issues.stream().filter(i -> i.startsWith("[ERROR]")).count();
    long warns = issues.stream().filter(i -> i.startsWith("[WARN]")).count();
    if (issues.isEmpty()) {
      validationStrip.setText("Validation: OK");
      validationStrip.setStyle("-fx-text-fill: #1b5e20;");
    } else {
      validationStrip.setText(
          String.format("Validation: %d error(s), %d warning(s)", errors, warns));
      validationStrip.setStyle(
          errors > 0 ? "-fx-text-fill: #b71c1c;" : "-fx-text-fill: #e65100;");
    }
  }

  private void saveGame() {
    performSave(true);
  }

  /**
   * Writes the current authoring state to disk. When {@code showSuccessDialog} is false (e.g. keyboard
   * save), errors are still shown; success is silent aside from {@link #refreshValidationStrip()}.
   */
  private void performSave(boolean showSuccessDialog) {
    if (currentFile == null) {
      currentFile = ResourcePaths.gamesRoot().resolve("new_game.json");
    }
    try {
      GameDefinition def = buildDefinition();
      new GameDefinitionWriter().write(def, currentFile);
      definitionDirty = false;
      populateGameSwitcher();
      syncSwitcherSelection();
      refreshLivePreviewAfterLoad();
      if (showSuccessDialog) {
        showAlert(Alert.AlertType.INFORMATION, "Saved", "Game saved to " + currentFile);
      }
    } catch (IOException ex) {
      showAlert(Alert.AlertType.ERROR, "Save Failed", ex.getMessage());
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

  /** Live snapshot for parameterized macros (deck/zone/phase ids from the current authoring UI). */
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
}
