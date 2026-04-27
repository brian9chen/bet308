package oogasalad.view.authoring;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.BorderWidths;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import java.io.InputStream;
import java.util.Optional;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.MenuButton;
import javafx.scene.control.SeparatorMenuItem;
import oogasalad.model.authoring.DeckDefinition;
import oogasalad.model.authoring.macro.MacroIndexItem;
import oogasalad.model.authoring.macro.MacroIndexLoader;
import oogasalad.model.authoring.macro.MacroScopes;
import oogasalad.model.authoring.macro.MacroSelection;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.data.Card;
import oogasalad.view.authoring.macro.DeckMacroApplier;
import oogasalad.view.authoring.macro.MacroAlerts;
import oogasalad.view.authoring.macro.ZoneMacroApplier;
import oogasalad.view.authoring.tutorial.AuthoringTutorial;
import oogasalad.util.ResourcePaths;
import oogasalad.view.card.Standard52CardImagePaths;

/**
 * Unified table authoring: zones on a schematic canvas, palette drag-and-drop, card source and rank
 * values, and deck configuration when a draw pile is selected.
 *
 * @author Andrew Li
 * @author Lydia Jung
 */
public class TableCanvasPanel extends VBox implements DeckMacroLoadTarget, ZoneMacroLoadTarget {

  private static final Path CARDS_DIR = ResourcePaths.cardsRoot();
  private static final String PALETTE_PREFIX = "PALETTE:";
  private static final double NODE_W = 180;
  private static final double NODE_H = 150;
  private static final double CANVAS_MIN_W = 420;
  private static final double CANVAS_MIN_H = 320;

  private enum PaletteKind {
    DRAW_PILE("Draw Pile", "drawPile"),
    DISCARD_PILE("Discard Pile", "discardPile"),
    PLAYER_HAND("Player Hand", "hand"),
    COMMUNITY_CARDS("Community Cards", "communityCards"),
    DEALER_HAND("Dealer Hand", "dealerHand");

    final String label;
    final String defaultId;

    PaletteKind(String label, String defaultId) {
      this.label = label;
      this.defaultId = defaultId;
    }

    ZoneDefinition createZone(String id) {
      return switch (this) {
        case DRAW_PILE -> new ZoneDefinition(
            id, null, Map.of("default", "faceDown"), "stack", false);
        case DISCARD_PILE -> new ZoneDefinition(
            id, null, Map.of("default", "faceUp"), "stack", false);
        case PLAYER_HAND -> new ZoneDefinition(
            id, null, Map.of("default", "faceUp"), "list", true);
        case COMMUNITY_CARDS -> new ZoneDefinition(
            id, null, Map.of("default", "faceUp"), "list", false);
        case DEALER_HAND -> new ZoneDefinition(
            id, "dealer", Map.of("default", "faceUp"), "list", false);
      };
    }
  }

  private final Map<String, ZoneDefinition> zones = new LinkedHashMap<>();
  private final Map<String, PaletteKind> zoneKindById = new LinkedHashMap<>();
  private final Map<String, List<Double>> layoutNorm = new LinkedHashMap<>();
  private final Map<String, StackPane> zoneNodes = new LinkedHashMap<>();

  private final Map<String, DeckDefinition> decks = new LinkedHashMap<>();
  private final ComboBox<String> sourceSelector = new ComboBox<>();
  private final FlowPane rankFlow = new FlowPane(10, 10);
  private final ListView<String> deckList = new ListView<>();
  private final TextField newDeckId = new TextField();
  private final ComboBox<String> shuffleBox = new ComboBox<>();
  private final ComboBox<String> drawBox = new ComboBox<>();
  private final CheckBox reshuffleCheck = new CheckBox("Re-shuffle when empty");
  private final ComboBox<String> deckIdCombo = new ComboBox<>();

  private final Pane canvasPane = new Pane();
  private final VBox deckSection = new VBox(8);
  private final VBox deckControlsInner = new VBox(8);
  private final Label deckHint = new Label();

  private String currentDeckSource;
  private final Map<String, List<Integer>> rankValues = new LinkedHashMap<>();
  private List<String> discoveredRanks = new ArrayList<>();
  private boolean suppressDeckWriteBack;

  private String selectedZoneId;
  private boolean canvasSizeListenersInstalled;

  public TableCanvasPanel() {
    getStyleClass().add("authoring-panel");
    setPadding(new Insets(16));
    setSpacing(10);

    HBox paletteRow = buildPalette();
    Region divider = new Region();
    VBox.setVgrow(divider, Priority.ALWAYS);

    HBox main = new HBox(12);
    main.setAlignment(Pos.TOP_LEFT);
    HBox.setHgrow(main, Priority.ALWAYS);
    VBox.setVgrow(main, Priority.ALWAYS);

    ScrollPane canvasScroll = new ScrollPane(canvasPane);
    canvasScroll.setFitToWidth(true);
    canvasScroll.setFitToHeight(true);
    canvasScroll.setMinViewportHeight(CANVAS_MIN_H);
    canvasScroll.getStyleClass().add("step-editor-scroll");
    canvasPane.setMinSize(CANVAS_MIN_W, CANVAS_MIN_H);
    canvasPane.getStyleClass().add("authoring-table-canvas");

    setupCanvasDnD();

    VBox sidebar = buildSidebar();
    sidebar.setPrefWidth(340);
    sidebar.setMinWidth(300);

    HBox.setHgrow(canvasScroll, Priority.ALWAYS);
    main.getChildren().addAll(canvasScroll, sidebar);

    getChildren().addAll(paletteRow, main);
  }

  private HBox buildPalette() {
    Label hint = new Label("Drag a zone type onto the table.");
    hint.getStyleClass().add("authoring-hint");
    AuthoringTutorial.register(hint, "authoring.tutorial.table.paletteHint");

    HBox row = new HBox(8);
    row.setAlignment(Pos.CENTER_LEFT);
    row.setSpacing(10);
    for (PaletteKind k : PaletteKind.values()) {
      Label chip = new Label(k.label);
      chip.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
      chip.setPadding(new Insets(8, 12, 8, 12));
      chip.getStyleClass().add("authoring-palette-chip");
      AuthoringTutorial.register(chip, paletteTutorialKey(k));
      chip.setTooltip(new Tooltip("Drag to place " + k.label));
      chip.setOnDragDetected(
          e -> {
            Dragboard db = chip.startDragAndDrop(TransferMode.COPY);
            ClipboardContent cc = new ClipboardContent();
            cc.putString(PALETTE_PREFIX + k.name());
            db.setContent(cc);
            e.consume();
          });
      row.getChildren().add(chip);
    }
    return new HBox(12, hint, row);
  }

  private static String paletteTutorialKey(PaletteKind k) {
    return switch (k) {
      case DRAW_PILE -> "authoring.tutorial.table.palette.drawPile";
      case DISCARD_PILE -> "authoring.tutorial.table.palette.discardPile";
      case PLAYER_HAND -> "authoring.tutorial.table.palette.playerHand";
      case COMMUNITY_CARDS -> "authoring.tutorial.table.palette.community";
      case DEALER_HAND -> "authoring.tutorial.table.palette.dealerHand";
    };
  }

  private void setupCanvasDnD() {
    canvasPane.setOnDragOver(
        e -> {
          Dragboard db = e.getDragboard();
          if (db.hasString() && db.getString().startsWith(PALETTE_PREFIX)) {
            e.acceptTransferModes(TransferMode.COPY);
          }
          e.consume();
        });
    canvasPane.setOnDragDropped(
        e -> {
          Dragboard db = e.getDragboard();
          boolean ok = false;
          if (db.hasString() && db.getString().startsWith(PALETTE_PREFIX)) {
            String name = db.getString().substring(PALETTE_PREFIX.length());
            try {
              PaletteKind kind = PaletteKind.valueOf(name);
              double px = e.getX();
              double py = e.getY();
              addZoneFromPalette(kind, px, py);
              ok = true;
            } catch (IllegalArgumentException ignored) {
              // ignore
            }
          }
          e.setDropCompleted(ok);
          e.consume();
        });
  }

  private void addZoneFromPalette(PaletteKind kind, double canvasX, double canvasY) {
    String id = uniqueId(kind.defaultId);
    ZoneDefinition z = kind.createZone(id);
    zones.put(id, z);
    zoneKindById.put(id, kind);
    double nx = clamp01((canvasX - NODE_W / 2) / Math.max(1, canvasPane.getWidth()));
    double ny = clamp01((canvasY - NODE_H / 2) / Math.max(1, canvasPane.getHeight()));
    layoutNorm.put(id, List.of(nx, ny));
    if (kind == PaletteKind.DRAW_PILE && decks.isEmpty()) {
      ensureDefaultDeck();
    }
    rebuildZoneNode(id);
    positionNode(id);
    selectZone(id);
  }

  private void ensureDefaultDeck() {
    if (!decks.containsKey("mainDeck")) {
      decks.put(
          "mainDeck",
          new DeckDefinition(
              "mainDeck",
              new ArrayList<>(),
              new DeckDefinition.ShuffleConfig("random"),
              new DeckDefinition.DrawConfig("top"),
              new DeckDefinition.ReshuffleConfig(false)));
      syncDeckListUi();
    }
  }

  private static String uniqueId(String base, java.util.function.Predicate<String> exists) {
    if (!exists.test(base)) {
      return base;
    }
    int n = 2;
    while (exists.test(base + n)) {
      n++;
    }
    return base + n;
  }

  private String uniqueId(String base) {
    return uniqueId(base, zones::containsKey);
  }

  private static double clamp01(double v) {
    return Math.max(0, Math.min(1, v));
  }

  private VBox buildSidebar() {
    VBox box = new VBox(12);
    Label sourceHeading = new Label("Card Source");
    sourceHeading.getStyleClass().add("authoring-heading");
    AuthoringTutorial.register(sourceHeading, "authoring.tutorial.table.cardSourceHeading");
    Label sourceHint =
        new Label(
            "Choose a card file (data/cards/*.json). Used with rank values to build card types.");
    sourceHint.getStyleClass().add("authoring-hint");
    sourceHint.setWrapText(true);
    AuthoringTutorial.register(sourceHint, "authoring.tutorial.table.cardSourceHint");
    populateSourceSelector();
    sourceSelector.setEditable(true);
    sourceSelector.setPrefWidth(280);
    sourceSelector.setOnAction(e -> onSourceChanged());
    Button refreshBtn = new Button("\u21BB Refresh");
    refreshBtn.getStyleClass().add("action-btn");
    refreshBtn.setOnAction(e -> populateSourceSelector());
    AuthoringTutorial.register(refreshBtn, "authoring.tutorial.table.refreshCardSources");
    HBox sourceRow = new HBox(8, sourceSelector, refreshBtn);
    sourceRow.setAlignment(Pos.CENTER_LEFT);

    Label rankHeading = new Label("Rank Values");
    rankHeading.getStyleClass().add("authoring-heading");
    AuthoringTutorial.register(rankHeading, "authoring.tutorial.table.rankValuesHeading");
    Label rankHint =
        new Label(
            "Click a rank card to add values. Chips show assigned numbers; remove with \u00D7.");
    rankHint.getStyleClass().add("authoring-hint");
    rankHint.setWrapText(true);
    AuthoringTutorial.register(rankHint, "authoring.tutorial.table.rankValuesHint");
    rankFlow.setPrefWrapLength(300);
    rankFlow.setOrientation(Orientation.HORIZONTAL);
    ScrollPane rankScroll = new ScrollPane(rankFlow);
    rankScroll.setFitToWidth(true);
    rankScroll.setPrefHeight(260);
    rankScroll.getStyleClass().add("step-editor-scroll");

    Label deckHeading = new Label("Deck configuration");
    deckHeading.getStyleClass().add("authoring-heading");
    AuthoringTutorial.register(deckHeading, "authoring.tutorial.table.deckConfigHeading");
    deckHint.getStyleClass().add("authoring-hint");
    deckHint.setWrapText(true);
    deckHint.setText("Select a draw pile on the canvas to edit decks.");
    AuthoringTutorial.register(deckHint, "authoring.tutorial.table.deckHint");

    shuffleBox.getItems().addAll("random", "none");
    shuffleBox.setValue("random");
    drawBox.getItems().addAll("top", "bottom", "random");
    drawBox.setValue("top");
    AuthoringTutorial.register(reshuffleCheck, "authoring.tutorial.table.reshuffleWhenEmpty");
    newDeckId.setPromptText("New deck id");
    newDeckId.setPrefWidth(140);
    Button addDeckBtn = new Button("Add");
    addDeckBtn.getStyleClass().addAll("action-btn", "btn-active");
    AuthoringTutorial.register(addDeckBtn, "authoring.tutorial.table.addDeck");
    addDeckBtn.setOnAction(
        e -> {
          String raw = newDeckId.getText().trim();
          if (raw.isEmpty() || decks.containsKey(raw)) {
            return;
          }
          decks.put(
              raw,
              new DeckDefinition(
                  raw,
                  new ArrayList<>(),
                  new DeckDefinition.ShuffleConfig(shuffleBox.getValue()),
                  new DeckDefinition.DrawConfig(drawBox.getValue()),
                  new DeckDefinition.ReshuffleConfig(reshuffleCheck.isSelected())));
          newDeckId.clear();
          syncDeckListUi();
          deckIdCombo.setValue(raw);
        });
    Button removeDeckBtn = new Button("Remove");
    removeDeckBtn.getStyleClass().add("action-btn");
    AuthoringTutorial.register(removeDeckBtn, "authoring.tutorial.table.removeDeck");
    removeDeckBtn.setOnAction(
        e -> {
          String sel = deckList.getSelectionModel().getSelectedItem();
          if (sel != null) {
            decks.remove(sel);
            syncDeckListUi();
          }
        });

    deckList.setPrefHeight(90);
    deckList
        .getSelectionModel()
        .selectedItemProperty()
        .addListener(
            (obs, o, sel) -> {
              if (sel != null) {
                deckIdCombo.setValue(sel);
                suppressDeckWriteBack = true;
                DeckDefinition d = decks.get(sel);
                if (d != null) {
                  if (d.shuffle() != null) {
                    shuffleBox.setValue(d.shuffle().strategy());
                  }
                  if (d.draw() != null) {
                    drawBox.setValue(d.draw().from());
                  }
                  reshuffleCheck.setSelected(d.reshuffle() != null && d.reshuffle().whenEmpty());
                }
                suppressDeckWriteBack = false;
              }
            });

    Runnable writeBackDeck =
        () -> {
          if (suppressDeckWriteBack) {
            return;
          }
          String sel = deckList.getSelectionModel().getSelectedItem();
          if (sel != null && decks.containsKey(sel)) {
            DeckDefinition old = decks.get(sel);
            decks.put(
                sel,
                new DeckDefinition(
                    sel,
                    old != null ? old.cards() : new ArrayList<>(),
                    new DeckDefinition.ShuffleConfig(shuffleBox.getValue()),
                    new DeckDefinition.DrawConfig(drawBox.getValue()),
                    new DeckDefinition.ReshuffleConfig(reshuffleCheck.isSelected())));
          }
        };
    shuffleBox.valueProperty().addListener((obs, o, n) -> writeBackDeck.run());
    drawBox.valueProperty().addListener((obs, o, n) -> writeBackDeck.run());
    reshuffleCheck.selectedProperty().addListener((obs, o, n) -> writeBackDeck.run());

    deckIdCombo.setOnAction(
        e -> {
          String v = deckIdCombo.getValue();
          if (v != null && decks.containsKey(v)) {
            deckList.getSelectionModel().select(v);
          }
        });

    GridPane deckProps = new GridPane();
    deckProps.setHgap(10);
    deckProps.setVgap(8);
    deckProps.addRow(
        0, propLabel("Active deck", "authoring.tutorial.table.activeDeck"), deckIdCombo);
    deckProps.addRow(1, propLabel("Shuffle", "authoring.tutorial.table.shuffle"), shuffleBox);
    deckProps.addRow(2, propLabel("Draw from", "authoring.tutorial.table.drawFrom"), drawBox);
    deckProps.addRow(3, new Label(), reshuffleCheck);

    HBox addRow = new HBox(8, newDeckId, addDeckBtn, removeDeckBtn);
    addRow.setAlignment(Pos.CENTER_LEFT);
    HBox deckSplit = new HBox(12, deckList, deckProps);
    HBox.setHgrow(deckList, Priority.ALWAYS);

    deckControlsInner.getChildren().setAll(addRow, deckSplit);
    deckSection.getChildren().setAll(deckHeading, deckHint, deckControlsInner, new Separator());

    box.getChildren()
        .addAll(
            sourceHeading,
            sourceHint,
            sourceRow,
            new Separator(),
            rankHeading,
            rankHint,
            rankScroll,
            new Separator(),
            deckSection);
    return box;
  }

  private static Label propLabel(String t, String tutorialBundleKey) {
    Label l = new Label(t);
    l.getStyleClass().add("authoring-label");
    AuthoringTutorial.register(l, tutorialBundleKey);
    return l;
  }

  private void syncDeckListUi() {
    List<String> keys = new ArrayList<>(decks.keySet());
    deckList.getItems().setAll(keys);
    deckIdCombo.getItems().setAll(keys);
    if (!keys.isEmpty() && deckList.getSelectionModel().getSelectedItem() == null) {
      deckList.getSelectionModel().select(0);
      deckIdCombo.setValue(keys.get(0));
    }
    updateDeckSectionVisibility();
  }

  private void populateSourceSelector() {
    String prev = sourceSelector.getValue();
    sourceSelector.getItems().clear();
    sourceSelector.getItems().addAll(discoverCardFiles());
    if (prev != null && sourceSelector.getItems().contains(prev)) {
      sourceSelector.setValue(prev);
    }
  }

  private List<String> discoverCardFiles() {
    List<String> result = new ArrayList<>();
    if (!Files.isDirectory(CARDS_DIR)) {
      return result;
    }
    try (DirectoryStream<Path> stream = Files.newDirectoryStream(CARDS_DIR, "*.json")) {
      for (Path entry : stream) {
        result.add("data/cards/" + entry.getFileName());
      }
    } catch (IOException ignored) {
      // ignore
    }
    Collections.sort(result);
    return result;
  }

  private void onSourceChanged() {
    String selected = sourceSelector.getValue();
    if (selected == null || selected.isBlank()) {
      return;
    }
    currentDeckSource = selected;
    discoveredRanks = loadRanksFromSource(selected);
    rebuildRankGrid();
  }

  private List<String> loadRanksFromSource(String sourcePath) {
    List<String> ranks = new ArrayList<>();
    Path path = ResourcePaths.resolveDataPrefixPath(sourcePath);
    if (!Files.exists(path)) {
      return ranks;
    }
    try (var reader = Files.newBufferedReader(path)) {
      JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
      JsonArray cards = root.getAsJsonArray("cards");
      for (JsonElement card : cards) {
        String rank = card.getAsJsonObject().get("rank").getAsString();
        if (!ranks.contains(rank)) {
          ranks.add(rank);
        }
      }
    } catch (Exception ignored) {
      // ignore
    }
    return ranks;
  }

  private String findFirstSuitForRank(String sourcePath, String rank) {
    Path path = ResourcePaths.resolveDataPrefixPath(sourcePath);
    if (!Files.exists(path)) {
      return "Hearts";
    }
    try (var reader = Files.newBufferedReader(path)) {
      JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
      JsonArray cards = root.getAsJsonArray("cards");
      for (JsonElement card : cards) {
        JsonObject co = card.getAsJsonObject();
        if (rank.equals(co.get("rank").getAsString())) {
          return co.get("suit").getAsString();
        }
      }
    } catch (Exception ignored) {
      // ignore
    }
    return "Hearts";
  }

  private void rebuildRankGrid() {
    rankFlow.getChildren().clear();
    if (discoveredRanks.isEmpty()) {
      Label emptyRanks = new Label("Select a card source to see ranks.");
      AuthoringTutorial.register(emptyRanks, "authoring.tutorial.table.rankGridPlaceholder");
      rankFlow.getChildren().add(emptyRanks);
      return;
    }
    boolean standard =
        currentDeckSource != null
            && currentDeckSource.toLowerCase(Locale.ROOT).contains("standard52");
    for (String rank : discoveredRanks) {
      VBox cell = buildRankCell(rank, standard);
      rankFlow.getChildren().add(cell);
    }
  }

  private VBox buildRankCell(String rank, boolean standard52Deck) {
    VBox cell = new VBox(6);
    cell.getStyleClass().add("authoring-rank-cell");
    cell.setPadding(new Insets(6));
    cell.setBorder(
        new Border(
            new BorderStroke(
                Color.web("#555"),
                BorderStrokeStyle.SOLID,
                new CornerRadii(6),
                new BorderWidths(1))));

    StackPane thumb = new StackPane();
    thumb.setPrefSize(56, 78);
    thumb.setMaxSize(56, 78);
    if (standard52Deck && currentDeckSource != null) {
      String suit = findFirstSuitForRank(currentDeckSource, rank);
      String id =
          rank.toLowerCase(Locale.ROOT).replace(" ", "_")
              + "_of_"
              + suit.toLowerCase(Locale.ROOT).replace(" ", "_");
      Card card = new Card(id, suit, rank);
      String path = Standard52CardImagePaths.faceImagePathFor(card);
      var url = TableCanvasPanel.class.getResource(path);
      if (url != null) {
        ImageView iv = new ImageView(new Image(url.toExternalForm(), true));
        iv.setFitWidth(54);
        iv.setFitHeight(76);
        iv.setPreserveRatio(true);
        thumb.getChildren().add(iv);
      } else {
        thumb.getChildren().add(placeholderThumb(rank));
      }
    } else {
      thumb.getChildren().add(placeholderThumb(rank));
    }

    Label rankLbl = new Label(rank);
    rankLbl.getStyleClass().add("authoring-label");
    AuthoringTutorial.register(rankLbl, "authoring.tutorial.table.rankLabel");

    FlowPane chips = new FlowPane(4, 4);
    chips.setPrefWrapLength(120);
    refreshRankChips(rank, chips);

    TextField addField = new TextField();
    addField.setPromptText("+ value");
    addField.getStyleClass().add("step-field");
    addField.setPrefWidth(90);
    addField.setOnAction(
        e -> {
          commitRankValue(rank, addField.getText(), chips);
          addField.clear();
        });

    cell.getChildren().addAll(thumb, rankLbl, chips, addField);
    return cell;
  }

  private StackPane placeholderThumb(String rank) {
    StackPane p = new StackPane();
    Region bg = new Region();
    bg.setMinSize(54, 76);
    bg.setStyle("-fx-background-color: #2a2a2a; -fx-background-radius: 4;");
    Label t = new Label(rank.length() > 4 ? rank.substring(0, 4) : rank);
    t.setStyle("-fx-text-fill: #ddd; -fx-font-size: 10px;");
    AuthoringTutorial.register(t, "authoring.tutorial.table.rankThumbAbbrev");
    p.getChildren().addAll(bg, t);
    return p;
  }

  private void refreshRankChips(String rank, FlowPane chips) {
    chips.getChildren().clear();
    List<Integer> vals = rankValues.getOrDefault(rank, List.of());
    for (int i = 0; i < vals.size(); i++) {
      int idx = i;
      int val = vals.get(i);
      Label l = new Label(String.valueOf(val));
      l.getStyleClass().add("authoring-rank-chip-label");
      AuthoringTutorial.register(l, "authoring.tutorial.table.rankValueChip");
      Button x = new Button("\u00D7");
      x.getStyleClass().add("authoring-rank-chip-remove");
      x.setOnAction(
          e -> {
            List<Integer> cur = new ArrayList<>(rankValues.getOrDefault(rank, List.of()));
            if (idx < cur.size()) {
              cur.remove(idx);
              if (cur.isEmpty()) {
                rankValues.remove(rank);
              } else {
                rankValues.put(rank, cur);
              }
              refreshRankChips(rank, chips);
            }
          });
      HBox chip = new HBox(2, l, x);
      chip.setAlignment(Pos.CENTER_LEFT);
      chip.getStyleClass().add("authoring-rank-chip");
      chips.getChildren().add(chip);
    }
  }

  private void commitRankValue(String rank, String text, FlowPane chips) {
    if (text == null || text.isBlank()) {
      return;
    }
    try {
      int v = Integer.parseInt(text.trim());
      List<Integer> cur = new ArrayList<>(rankValues.getOrDefault(rank, List.of()));
      cur.add(v);
      rankValues.put(rank, cur);
      refreshRankChips(rank, chips);
    } catch (NumberFormatException ignored) {
      // ignore invalid
    }
  }

  public void load(
      Map<String, ZoneDefinition> zoneDefs,
      Map<String, DeckDefinition> deckDefs,
      String deckSource,
      Map<String, List<Integer>> rankVals,
      Map<String, List<Double>> layout) {
    zones.clear();
    zoneKindById.clear();
    layoutNorm.clear();
    zoneNodes.clear();
    canvasPane.getChildren().clear();
    decks.clear();
    deckList.getItems().clear();
    rankValues.clear();
    discoveredRanks.clear();
    selectedZoneId = null;

    if (zoneDefs != null) {
      for (Map.Entry<String, ZoneDefinition> e : zoneDefs.entrySet()) {
        zones.put(e.getKey(), e.getValue());
        zoneKindById.put(e.getKey(), inferKind(e.getKey(), e.getValue()));
      }
    }
    if (deckDefs != null) {
      decks.putAll(deckDefs);
    }

    if (deckSource != null && !deckSource.isBlank()) {
      currentDeckSource = deckSource;
      sourceSelector.setValue(deckSource);
      discoveredRanks = loadRanksFromSource(deckSource);
    } else {
      currentDeckSource = null;
      sourceSelector.setValue(null);
    }

    if (rankVals != null) {
      rankValues.putAll(rankVals);
    }

    if (layout != null && !layout.isEmpty()) {
      for (Map.Entry<String, List<Double>> e : layout.entrySet()) {
        if (e.getValue() != null && e.getValue().size() >= 2) {
          layoutNorm.put(
              e.getKey(),
              List.of(
                  clamp01(e.getValue().get(0)),
                  clamp01(e.getValue().get(1))));
        }
      }
    }

    int i = 0;
    for (String zid : zones.keySet()) {
      if (!layoutNorm.containsKey(zid)) {
        double nx = 0.05 + (i % 3) * 0.28;
        double ny = 0.08 + (i / 3) * 0.22;
        layoutNorm.put(zid, List.of(nx, ny));
        i++;
      }
    }

    for (String zid : zones.keySet()) {
      rebuildZoneNode(zid);
    }
    if (!canvasSizeListenersInstalled) {
      canvasSizeListenersInstalled = true;
      canvasPane
          .widthProperty()
          .addListener((obs, o, n) -> zones.keySet().forEach(this::positionNode));
      canvasPane
          .heightProperty()
          .addListener((obs, o, n) -> zones.keySet().forEach(this::positionNode));
    }

    syncDeckListUi();
    rebuildRankGrid();
    javafx.application.Platform.runLater(
        () -> {
          zones.keySet().forEach(this::positionNode);
          if (!zones.isEmpty()) {
            selectZone(zones.keySet().iterator().next());
          }
          updateDeckSectionVisibility();
        });
  }

  private static PaletteKind inferKind(String id, ZoneDefinition z) {
    String lower = id.toLowerCase(Locale.ROOT);
    if ("drawpile".equals(lower) || (lower.contains("draw") && lower.contains("pile"))) {
      return PaletteKind.DRAW_PILE;
    }
    if (lower.contains("discard")) {
      return PaletteKind.DISCARD_PILE;
    }
    if (z.perPlayer() && "list".equals(z.ordering())) {
      return PaletteKind.PLAYER_HAND;
    }
    if ("dealer".equalsIgnoreCase(z.owner())) {
      return PaletteKind.DEALER_HAND;
    }
    if (lower.contains("community")) {
      return PaletteKind.COMMUNITY_CARDS;
    }
    return PaletteKind.PLAYER_HAND;
  }

  private void rebuildZoneNode(String zoneId) {
    canvasPane.getChildren().remove(zoneNodes.remove(zoneId));
    ZoneDefinition z = zones.get(zoneId);
    if (z == null) {
      return;
    }
    PaletteKind kind = zoneKindById.getOrDefault(zoneId, inferKind(zoneId, z));

    StackPane root = new StackPane();
    root.setPrefSize(NODE_W, NODE_H);
    root.setMaxSize(NODE_W, NODE_H);
    root.getStyleClass().add("authoring-zone-node");
    if (zoneId.equals(selectedZoneId)) {
      root.getStyleClass().add("authoring-zone-node-selected");
    }

    BorderPane shell = new BorderPane();
    Region bg = new Region();
    bg.setStyle("-fx-background-color: rgba(40,40,48,0.92); -fx-background-radius: 8;");
    shell.setCenter(bg);

    Label title = new Label(zoneId);
    title.getStyleClass().add("authoring-zone-title");
    AuthoringTutorial.register(title, "authoring.tutorial.table.zoneTitle");
    title.setMaxWidth(NODE_W - 12);
    title.setOnMouseClicked(
        e -> {
          if (e.getClickCount() == 2) {
            renameZone(zoneId);
          }
        });

    MenuButton visBtn = buildVisibilityMenu(zoneId, z.visibility().getOrDefault("default",
        "faceDown"));
    MenuButton ordBtn = buildOrderingMenu(zoneId, z.ordering());
    MenuButton roleBtn = buildEffectRoleMenu(zoneId, z.effectRole());

    HBox row1 = new HBox(6, visBtn, ordBtn);
    row1.setAlignment(Pos.CENTER);

    CheckBox perChk = new CheckBox("Per-player");
    perChk.setSelected(z.perPlayer());
    perChk.setTooltip(
        new Tooltip("When on, one instance of this zone is created per non-dealer player."));
    perChk.getStyleClass().add("authoring-hint");
    AuthoringTutorial.register(perChk, "authoring.tutorial.table.zonePerPlayer");
    perChk.setOnAction(
        e -> {
          ZoneDefinition cur = zones.get(zoneId);
          if (cur == null) {
            return;
          }
          zones.put(
              zoneId,
              new ZoneDefinition(
                  cur.id(),
                  cur.owner(),
                  cur.visibility(),
                  cur.ordering(),
                  perChk.isSelected(),
                  cur.effectRole()));
        });

    HBox row2 = new HBox(6, roleBtn, perChk);
    row2.setAlignment(Pos.CENTER);

    VBox top = new VBox(4, title, row1, row2);
    top.setPadding(new Insets(6, 8, 4, 8));
    shell.setTop(top);

    Label kindLbl = new Label(kind.label);
    kindLbl.getStyleClass().add("authoring-hint");
    kindLbl.setWrapText(true);
    AuthoringTutorial.register(kindLbl, "authoring.tutorial.table.zoneKindLabel");
    shell.setBottom(kindLbl);
    BorderPane.setMargin(kindLbl, new Insets(0, 8, 6, 8));

    root.getChildren().add(shell);

    root.setOnMousePressed(
        e -> {
          selectZone(zoneId);
          root.setUserData(
              new double[] {
                e.getSceneX(), e.getSceneY(), root.getLayoutX(), root.getLayoutY()
              });
        });
    root.setOnMouseDragged(
        e -> {
          double[] d = (double[]) root.getUserData();
          if (d == null) {
            return;
          }
          double dx = e.getSceneX() - d[0];
          double dy = e.getSceneY() - d[1];
          double nx = d[2] + dx;
          double ny = d[3] + dy;
          double maxX = Math.max(0, canvasPane.getWidth() - NODE_W);
          double maxY = Math.max(0, canvasPane.getHeight() - NODE_H);
          nx = Math.max(0, Math.min(maxX, nx));
          ny = Math.max(0, Math.min(maxY, ny));
          root.setLayoutX(nx);
          root.setLayoutY(ny);
          layoutNorm.put(
              zoneId,
              List.of(
                  nx / Math.max(1, canvasPane.getWidth()),
                  ny / Math.max(1, canvasPane.getHeight())));
          e.consume();
        });

    ContextMenu menu = new ContextMenu();
    MenuItem del = new MenuItem("Remove zone");
    del.setOnAction(
        e -> {
          zones.remove(zoneId);
          zoneKindById.remove(zoneId);
          layoutNorm.remove(zoneId);
          canvasPane.getChildren().remove(root);
          zoneNodes.remove(zoneId);
          if (zoneId.equals(selectedZoneId)) {
            selectedZoneId = zones.isEmpty() ? null : zones.keySet().iterator().next();
            updateDeckSectionVisibility();
            if (selectedZoneId != null) {
              selectZone(selectedZoneId);
            }
          }
        });
    menu.getItems().add(del);
    root.setOnContextMenuRequested(e -> menu.show(root, e.getScreenX(), e.getScreenY()));

    zoneNodes.put(zoneId, root);
    canvasPane.getChildren().add(root);
  }

  private MenuButton buildEffectRoleMenu(String zoneId, ZoneDefinition.EffectRole initial) {
    MenuButton btn = new MenuButton(effectRoleShort(initial));
    btn.setTooltip(new Tooltip(effectRoleTooltip()));
    btn.getStyleClass().add("authoring-role-menu");
    btn.setMinWidth(30);
    for (ZoneDefinition.EffectRole role : ZoneDefinition.EffectRole.values()) {
      MenuItem mi = new MenuItem(effectRoleLabel(role));
      mi.setOnAction(
          e -> {
            ZoneDefinition cur = zones.get(zoneId);
            if (cur == null) {
              return;
            }
            zones.put(
                zoneId,
                new ZoneDefinition(
                    cur.id(),
                    cur.owner(),
                    cur.visibility(),
                    cur.ordering(),
                    cur.perPlayer(),
                    role));
            btn.setText(effectRoleShort(role));
          });
      btn.getItems().add(mi);
    }
    return btn;
  }

  private static String effectRoleShort(ZoneDefinition.EffectRole role) {
    if (role == null) {
      return "∅";
    }
    return switch (role) {
      case NONE -> "∅";
      case HAND -> "H";
      case PLAY -> "P";
      case DISCARD -> "D";
    };
  }

  private static String effectRoleLabel(ZoneDefinition.EffectRole role) {
    return switch (role) {
      case NONE -> "None (no auto-fire)";
      case HAND -> "Hand — fire onDraw on arrival";
      case PLAY -> "Play — fire onPlay on arrival";
      case DISCARD -> "Discard — fire onDiscard on arrival";
    };
  }

  private static String effectRoleTooltip() {
    return "Effect role: controls which card-effect trigger auto-fires"
        + " when a card arrives in this zone (None / Hand=onDraw / Play=onPlay / Discard=onDiscard).";
  }

  private MenuButton buildVisibilityMenu(String zoneId, String initial) {
    MenuButton btn = new MenuButton(visibilityLabel(initial));
    btn.setTooltip(new Tooltip(
        "Default visibility of cards in this zone. Owner-only shows cards only to the zone owner."));
    btn.getStyleClass().add("authoring-role-menu");
    btn.setMinWidth(90);
    for (String v : new String[] {"faceDown", "faceUp", "ownerOnly"}) {
      MenuItem mi = new MenuItem(visibilityLabel(v));
      mi.setOnAction(
          e -> {
            ZoneDefinition cur = zones.get(zoneId);
            if (cur == null) {
              return;
            }
            zones.put(
                zoneId,
                new ZoneDefinition(
                    cur.id(),
                    cur.owner(),
                    Map.of("default", v),
                    cur.ordering(),
                    cur.perPlayer(),
                    cur.effectRole()));
            btn.setText(visibilityLabel(v));
          });
      btn.getItems().add(mi);
    }
    return btn;
  }

  private static String visibilityLabel(String v) {
    return switch (v) {
      case "faceDown" -> "Face down";
      case "faceUp" -> "Face up";
      case "ownerOnly" -> "Owner only";
      default -> v;
    };
  }

  private MenuButton buildOrderingMenu(String zoneId, String initial) {
    MenuButton btn = new MenuButton(orderingLabel(initial));
    btn.setTooltip(new Tooltip(
        "Pile = LIFO stack (e.g. draw/discard piles, only top card is touched)."
            + " Hand = ordered list (cards have positions, e.g. player hands)."));
    btn.getStyleClass().add("authoring-role-menu");
    btn.setMinWidth(70);
    for (String o : new String[] {"stack", "list"}) {
      MenuItem mi = new MenuItem(orderingLabel(o));
      mi.setOnAction(
          e -> {
            ZoneDefinition cur = zones.get(zoneId);
            if (cur == null) {
              return;
            }
            zones.put(
                zoneId,
                new ZoneDefinition(
                    cur.id(),
                    cur.owner(),
                    cur.visibility(),
                    o,
                    cur.perPlayer(),
                    cur.effectRole()));
            btn.setText(orderingLabel(o));
          });
      btn.getItems().add(mi);
    }
    return btn;
  }

  private static String orderingLabel(String o) {
    return switch (o) {
      case "stack" -> "Pile";
      case "list" -> "Hand";
      default -> o;
    };
  }

  private void renameZone(String zoneId) {
    TextInputDialog dlg = new TextInputDialog(zoneId);
    dlg.setTitle("Rename zone");
    dlg.setHeaderText("New zone id");
    dlg.showAndWait().ifPresent(
        raw -> {
          String nid = raw.trim();
          if (nid.isEmpty() || nid.equals(zoneId) || zones.containsKey(nid)) {
            return;
          }
          ZoneDefinition z = zones.remove(zoneId);
          zones.put(
              nid,
              new ZoneDefinition(
                  nid,
                  z.owner(),
                  z.visibility(),
                  z.ordering(),
                  z.perPlayer(),
                  z.effectRole()));
          PaletteKind k = zoneKindById.remove(zoneId);
          if (k != null) {
            zoneKindById.put(nid, k);
          }
          List<Double> pos = layoutNorm.remove(zoneId);
          if (pos != null) {
            layoutNorm.put(nid, pos);
          }
          StackPane node = zoneNodes.remove(zoneId);
          canvasPane.getChildren().remove(node);
          if (zoneId.equals(selectedZoneId)) {
            selectedZoneId = nid;
          }
          rebuildZoneNode(nid);
          positionNode(nid);
          selectZone(nid);
        });
  }

  private void selectZone(String zoneId) {
    selectedZoneId = zoneId;
    for (Map.Entry<String, StackPane> e : zoneNodes.entrySet()) {
      e.getValue().getStyleClass().remove("authoring-zone-node-selected");
      if (e.getKey().equals(zoneId)) {
        e.getValue().getStyleClass().add("authoring-zone-node-selected");
      }
    }
    updateDeckSectionVisibility();
  }

  private boolean isDrawPileSelection() {
    if (selectedZoneId == null) {
      return false;
    }
    PaletteKind k = zoneKindById.get(selectedZoneId);
    if (k == PaletteKind.DRAW_PILE) {
      return true;
    }
    return "drawPile".equalsIgnoreCase(selectedZoneId);
  }

  private void updateDeckSectionVisibility() {
    boolean show = isDrawPileSelection();
    deckControlsInner.setVisible(show);
    deckControlsInner.setManaged(show);
    if (show) {
      deckHint.setText("Decks for this game. Add or select a deck to edit shuffle and draw rules.");
      if (decks.isEmpty()) {
        ensureDefaultDeck();
      }
    } else {
      deckHint.setText("Select a draw pile on the table to edit deck definitions.");
    }
  }

  private void positionNode(String zoneId) {
    StackPane node = zoneNodes.get(zoneId);
    List<Double> norm = layoutNorm.get(zoneId);
    if (node == null || norm == null) {
      return;
    }
    double w = canvasPane.getWidth() > 0 ? canvasPane.getWidth() : CANVAS_MIN_W;
    double h = canvasPane.getHeight() > 0 ? canvasPane.getHeight() : CANVAS_MIN_H;
    node.setLayoutX(norm.get(0) * w);
    node.setLayoutY(norm.get(1) * h);
  }

  public Map<String, ZoneDefinition> buildZones() {
    return new LinkedHashMap<>(zones);
  }

  public Map<String, DeckDefinition> buildDecks() {
    return new LinkedHashMap<>(decks);
  }

  public String buildDeckSource() {
    return currentDeckSource;
  }

  public Map<String, List<Integer>> buildRankValues() {
    return new LinkedHashMap<>(rankValues);
  }

  public List<String> getDiscoveredRanks() {
    return new ArrayList<>(discoveredRanks);
  }

  /** Normalized canvas coordinates [0,1] per zone id for JSON round-trip. */
  public Map<String, List<Double>> buildAuthoringZoneLayout() {
    return new LinkedHashMap<>(layoutNorm);
  }

  /**
   * Partial load: replaces only deck-related state (decks, source, rank values) without touching
   * zones or canvas layout. Used by {@link DeckMacroApplier}.
   */
  public void loadDecks(
      Map<String, DeckDefinition> deckDefs, String deckSource,
      Map<String, List<Integer>> rankVals) {
    decks.clear();
    deckList.getItems().clear();
    rankValues.clear();
    discoveredRanks.clear();

    if (deckDefs != null) {
      decks.putAll(deckDefs);
    }
    if (deckSource != null && !deckSource.isBlank()) {
      currentDeckSource = deckSource;
      sourceSelector.setValue(deckSource);
      discoveredRanks = loadRanksFromSource(deckSource);
    }
    if (rankVals != null) {
      rankValues.putAll(rankVals);
    }
    syncDeckListUi();
    rebuildRankGrid();
  }

  /**
   * Partial load: replaces only zone definitions, rebuilding the canvas nodes. Existing deck
   * configuration and rank values are preserved. Used by {@link ZoneMacroApplier}.
   */
  public void loadZones(Map<String, ZoneDefinition> zoneDefs) {
    zones.clear();
    zoneKindById.clear();
    layoutNorm.clear();
    zoneNodes.clear();
    canvasPane.getChildren().clear();
    selectedZoneId = null;

    if (zoneDefs != null) {
      int i = 0;
      for (Map.Entry<String, ZoneDefinition> e : zoneDefs.entrySet()) {
        zones.put(e.getKey(), e.getValue());
        zoneKindById.put(e.getKey(), inferKind(e.getKey(), e.getValue()));
        double nx = 0.05 + (i % 3) * 0.28;
        double ny = 0.08 + (i / 3) * 0.22;
        layoutNorm.put(e.getKey(), List.of(nx, ny));
        i++;
      }
      for (String zid : zones.keySet()) {
        rebuildZoneNode(zid);
      }
    }
    javafx.application.Platform.runLater(() -> {
      zones.keySet().forEach(this::positionNode);
      if (!zones.isEmpty()) {
        selectZone(zones.keySet().iterator().next());
      }
      updateDeckSectionVisibility();
    });
  }

  private Runnable onMacroApplied = () -> {};

  /** Installs a single combined Macros menu with deck and zone sections. */
  public void installMacros(Runnable markDirty) {
    this.onMacroApplied = markDirty != null ? markDirty : () -> {};
    MenuButton menu = new MenuButton("Macros");
    menu.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");

    List<MacroIndexItem> deckEntries = MacroIndexLoader.load(MacroScopes.DECKS);
    List<MacroIndexItem> zoneEntries = MacroIndexLoader.load(MacroScopes.ZONES);

    if (deckEntries.isEmpty() && zoneEntries.isEmpty()) {
      MenuItem none = new MenuItem("(no macros yet)");
      none.setDisable(true);
      menu.getItems().add(none);
    } else {
      addMacroSection(menu, "— Decks —", MacroScopes.DECKS, deckEntries, this::applyDeckMacro);
      if (!deckEntries.isEmpty() && !zoneEntries.isEmpty()) {
        menu.getItems().add(new SeparatorMenuItem());
      }
      addMacroSection(menu, "— Zones —", MacroScopes.ZONES, zoneEntries, this::applyZoneMacro);
    }

    HBox bar = new HBox(8, menu);
    bar.setAlignment(Pos.CENTER_LEFT);
    getChildren().add(0, bar);
  }

  private static void addMacroSection(
      MenuButton menu, String header, String scope,
      List<MacroIndexItem> entries,
      java.util.function.Consumer<MacroSelection> onPick) {
    if (entries.isEmpty()) {
      return;
    }
    MenuItem heading = new MenuItem(header);
    heading.setDisable(true);
    heading.setStyle("-fx-font-weight: bold;");
    menu.getItems().add(heading);
    for (MacroIndexItem e : entries) {
      MenuItem item = new MenuItem(e.label());
      MacroSelection sel = new MacroSelection(scope, e);
      item.setOnAction(ev -> onPick.accept(sel));
      menu.getItems().add(item);
    }
  }

  private void applyDeckMacro(MacroSelection selection) {
    if (!decks.isEmpty() || (currentDeckSource != null && !currentDeckSource.isBlank())) {
      Optional<ButtonType> choice = confirmReplace(
          "Apply deck macro",
          "Replace card source, rank values, and deck definitions with this macro?");
      if (choice.isEmpty() || choice.get() != ButtonType.OK) {
        return;
      }
    }
    try (InputStream in = getClass().getResourceAsStream(selection.fullClasspath())) {
      if (in == null) {
        throw new IOException("Resource not found: " + selection.fullClasspath());
      }
      DeckMacroApplier.apply(in, this);
      onMacroApplied.run();
    } catch (IOException ex) {
      MacroAlerts.showError("Macro failed", ex);
    }
  }

  private void applyZoneMacro(MacroSelection selection) {
    if (!zones.isEmpty()) {
      Optional<ButtonType> choice = confirmReplace(
          "Apply zone macro", "Replace all zone definitions with this macro?");
      if (choice.isEmpty() || choice.get() != ButtonType.OK) {
        return;
      }
    }
    try (InputStream in = getClass().getResourceAsStream(selection.fullClasspath())) {
      if (in == null) {
        throw new IOException("Resource not found: " + selection.fullClasspath());
      }
      ZoneMacroApplier.apply(in, this);
      onMacroApplied.run();
    } catch (IOException ex) {
      MacroAlerts.showError("Macro failed", ex);
    }
  }

  private static Optional<ButtonType> confirmReplace(String title, String message) {
    Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
    confirm.setTitle(title);
    confirm.setHeaderText(null);
    confirm.setContentText(message);
    return confirm.showAndWait();
  }
}
