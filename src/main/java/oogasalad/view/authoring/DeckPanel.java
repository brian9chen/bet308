package oogasalad.view.authoring;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import oogasalad.model.authoring.DeckDefinition;
import oogasalad.model.authoring.MacroScopes;
import oogasalad.model.authoring.MacroSelection;

/**
 * Authoring panel for card sources, rank values, and deck configuration. Allows users to pick a
 * card file (standard52, uno, etc.), assign numeric values to each rank, and configure deck
 * shuffle/draw behavior.
 */
public class DeckPanel extends VBox {

  private static final Path CARDS_DIR = Path.of("data/cards");

  private final ComboBox<String> sourceSelector = new ComboBox<>();
  private final VBox rankValuesBox = new VBox(4);
  private final ListView<String> deckList = new ListView<>();
  private final Map<String, DeckDefinition> decks = new LinkedHashMap<>();
  private final TextField newDeckId = new TextField();
  private final ComboBox<String> shuffleBox = new ComboBox<>();
  private final ComboBox<String> drawBox = new ComboBox<>();
  private final CheckBox reshuffleCheck = new CheckBox("Re-shuffle when empty");

  private String currentDeckSource;
  private final Map<String, List<Integer>> rankValues = new LinkedHashMap<>();
  private final Map<String, List<Integer>> rankValueEditors = new LinkedHashMap<>();
  private List<String> discoveredRanks = new ArrayList<>();
  private boolean suppressWriteBack;

  private Runnable onMacroApplied = () -> {};

  public DeckPanel() {
    getStyleClass().add("authoring-panel");
    setPadding(new Insets(20));
    setSpacing(12);

    VBox sourceSection = buildSourceSection();
    VBox rankSection = buildRankValuesSection();
    VBox deckSection = buildDeckConfigSection();

    getChildren().addAll(sourceSection, rankSection, deckSection);
  }

  // ── Card Source Section ───────────────────────────────

  private VBox buildSourceSection() {
    Label heading = new Label("Card Source");
    heading.getStyleClass().add("authoring-heading");

    Label hint = new Label(
        "Choose a card file that defines the suits and ranks in your game. "
            + "Card files live in data/cards/.");
    hint.getStyleClass().add("authoring-hint");
    hint.setWrapText(true);

    populateSourceSelector();
    sourceSelector.setEditable(true);
    sourceSelector.setPrefWidth(300);
    sourceSelector.setOnAction(e -> onSourceChanged());

    Button refreshBtn = new Button("\u21BB Refresh");
    refreshBtn.getStyleClass().add("action-btn");
    refreshBtn.setOnAction(e -> populateSourceSelector());

    HBox row = new HBox(8, sourceSelector, refreshBtn);
    row.setAlignment(Pos.CENTER_LEFT);

    return new VBox(8, heading, hint, row);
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
        result.add("data/cards/" + entry.getFileName().toString());
      }
    } catch (IOException ignored) {
      // Fallback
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
    rebuildRankValuesUI();
  }

  private List<String> loadRanksFromSource(String sourcePath) {
    List<String> ranks = new ArrayList<>();
    Path path = Path.of(sourcePath);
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
      // Graceful fallback
    }
    return ranks;
  }

  // ── Rank Values Section ───────────────────────────────

  private VBox buildRankValuesSection() {
    Label heading = new Label("Rank Values");
    heading.getStyleClass().add("authoring-heading");

    Label hint = new Label(
        "Assign numeric values to each rank. Some ranks can have multiple values "
            + "(e.g. Ace = 1 or 11 in Blackjack). Leave blank to use the rank's text as-is.");
    hint.getStyleClass().add("authoring-hint");
    hint.setWrapText(true);

    ScrollPane scroll = new ScrollPane(rankValuesBox);
    scroll.setFitToWidth(true);
    scroll.setPrefHeight(200);
    scroll.getStyleClass().add("step-editor-scroll");

    return new VBox(8, heading, hint, scroll);
  }

  private void rebuildRankValuesUI() {
    rankValuesBox.getChildren().clear();
    rankValueEditors.clear();

    if (discoveredRanks.isEmpty()) {
      rankValuesBox.getChildren().add(
          new Label("Select a card source to see available ranks."));
      return;
    }

    GridPane grid = new GridPane();
    grid.setHgap(10);
    grid.setVgap(6);
    grid.addRow(0, boldLabel("Rank"), boldLabel("Values (comma-separated)"));

    int row = 1;
    for (String rank : discoveredRanks) {
      Label rankLabel = new Label(rank);
      rankLabel.getStyleClass().add("authoring-label");
      rankLabel.setMinWidth(100);

      List<Integer> existing = rankValues.getOrDefault(rank, List.of());
      String valStr = existing.isEmpty() ? "" : joinInts(existing);
      TextField valField = new TextField(valStr);
      valField.setPromptText("e.g. 10 or 1,11");
      valField.getStyleClass().add("step-field");
      valField.setPrefWidth(160);

      String rankKey = rank;
      valField.textProperty().addListener((obs, o, v) -> {
        List<Integer> parsed = parseIntList(v);
        if (parsed.isEmpty()) {
          rankValues.remove(rankKey);
        } else {
          rankValues.put(rankKey, parsed);
        }
      });

      grid.addRow(row++, rankLabel, valField);
    }

    rankValuesBox.getChildren().add(grid);
  }

  // ── Deck Config Section ───────────────────────────────

  private VBox buildDeckConfigSection() {
    Label heading = new Label("Deck Definitions");
    heading.getStyleClass().add("authoring-heading");

    Label hint = new Label(
        "Configure how decks are shuffled and drawn. Most games need one deck.");
    hint.getStyleClass().add("authoring-hint");
    hint.setWrapText(true);

    shuffleBox.getItems().addAll("random", "none");
    shuffleBox.setValue("random");
    drawBox.getItems().addAll("top", "bottom", "random");
    drawBox.setValue("top");

    newDeckId.setPromptText("Deck ID (e.g. standard52)");
    newDeckId.setPrefWidth(180);

    Button addBtn = new Button("Add Deck");
    addBtn.getStyleClass().addAll("action-btn", "btn-active");
    addBtn.setOnAction(e -> {
      String id = newDeckId.getText().trim();
      if (!id.isEmpty() && !decks.containsKey(id)) {
        DeckDefinition def = new DeckDefinition(
            id, new ArrayList<>(),
            new DeckDefinition.ShuffleConfig(shuffleBox.getValue()),
            new DeckDefinition.DrawConfig(drawBox.getValue()),
            new DeckDefinition.ReshuffleConfig(reshuffleCheck.isSelected()));
        decks.put(id, def);
        deckList.getItems().add(id);
        newDeckId.clear();
      }
    });

    Button removeBtn = new Button("Remove");
    removeBtn.getStyleClass().add("action-btn");
    removeBtn.setOnAction(e -> {
      String sel = deckList.getSelectionModel().getSelectedItem();
      if (sel != null) {
        decks.remove(sel);
        deckList.getItems().remove(sel);
      }
    });

    deckList.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
      if (sel != null && decks.containsKey(sel)) {
        suppressWriteBack = true;
        DeckDefinition d = decks.get(sel);
        if (d.shuffle() != null) {
          shuffleBox.setValue(d.shuffle().strategy());
        }
        if (d.draw() != null) {
          drawBox.setValue(d.draw().from());
        }
        reshuffleCheck.setSelected(d.reshuffle() != null && d.reshuffle().whenEmpty());
        suppressWriteBack = false;
      }
    });

    Runnable writeBackDeck = () -> {
      if (suppressWriteBack) {
        return;
      }
      String sel = deckList.getSelectionModel().getSelectedItem();
      if (sel != null) {
        DeckDefinition old = decks.get(sel);
        decks.put(sel, new DeckDefinition(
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

    HBox controls = new HBox(8, newDeckId, addBtn, removeBtn);
    controls.setAlignment(Pos.CENTER_LEFT);

    GridPane deckProps = new GridPane();
    deckProps.setHgap(10);
    deckProps.setVgap(8);
    deckProps.addRow(0, propLabel("Shuffle"), shuffleBox);
    deckProps.addRow(1, propLabel("Draw From"), drawBox);
    deckProps.addRow(2, propLabel(""), reshuffleCheck);

    deckList.setPrefHeight(100);

    HBox split = new HBox(16, deckList, deckProps);
    HBox.setHgrow(deckList, Priority.ALWAYS);

    return new VBox(8, heading, hint, controls, split);
  }

  // ── Public API ────────────────────────────────────────

  public void load(Map<String, DeckDefinition> defs, String deckSource,
      Map<String, List<Integer>> rankVals) {
    decks.clear();
    deckList.getItems().clear();
    rankValues.clear();
    discoveredRanks.clear();

    if (defs != null) {
      decks.putAll(defs);
      deckList.getItems().addAll(defs.keySet());
    }

    if (deckSource != null && !deckSource.isBlank()) {
      currentDeckSource = deckSource;
      sourceSelector.setValue(deckSource);
      discoveredRanks = loadRanksFromSource(deckSource);
    }

    if (rankVals != null) {
      rankValues.putAll(rankVals);
    }

    rebuildRankValuesUI();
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

  /**
   * Adds a Macros menu above the deck UI. Invokes {@code markDirty} after a deck macro is applied.
   */
  public void installMacros(Runnable markDirty) {
    this.onMacroApplied = markDirty != null ? markDirty : () -> {};
    HBox bar = new HBox(8, AuthoringMacroMenu.create(MacroScopes.DECKS, this::applyDeckMacro));
    bar.setAlignment(Pos.CENTER_LEFT);
    getChildren().add(0, bar);
  }

  private void applyDeckMacro(MacroSelection selection) {
    applyDeckMacroFromClasspath(selection.fullClasspath());
  }

  private void applyDeckMacroFromClasspath(String classpath) {
    if (hasDeckAuthoringContent()) {
      Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
      confirm.setTitle("Apply deck macro");
      confirm.setHeaderText(null);
      confirm.setContentText(
          "Replace card source, rank values, and deck definitions with this macro?");
      Optional<ButtonType> choice = confirm.showAndWait();
      if (choice.isEmpty() || choice.get() != ButtonType.OK) {
        return;
      }
    }
    try (InputStream in = getClass().getResourceAsStream(classpath)) {
      if (in == null) {
        throw new IOException("Resource not found: " + classpath);
      }
      DeckMacroApplier.apply(in, this);
      onMacroApplied.run();
    } catch (IOException ex) {
      Alert alert = new Alert(Alert.AlertType.ERROR);
      alert.setTitle("Macro failed");
      alert.setHeaderText(null);
      alert.setContentText(ex.getMessage());
      alert.showAndWait();
    }
  }

  private boolean hasDeckAuthoringContent() {
    return (currentDeckSource != null && !currentDeckSource.isBlank())
        || !decks.isEmpty()
        || !rankValues.isEmpty();
  }

  public List<String> getDiscoveredRanks() {
    return new ArrayList<>(discoveredRanks);
  }

  // ── Helpers ───────────────────────────────────────────

  private List<Integer> parseIntList(String text) {
    List<Integer> result = new ArrayList<>();
    if (text == null || text.isBlank()) {
      return result;
    }
    for (String part : text.split("[,\\s]+")) {
      try {
        result.add(Integer.parseInt(part.trim()));
      } catch (NumberFormatException ignored) {
        // Skip non-numeric
      }
    }
    return result;
  }

  private String joinInts(List<Integer> values) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < values.size(); i++) {
      if (i > 0) {
        sb.append(", ");
      }
      sb.append(values.get(i));
    }
    return sb.toString();
  }

  private Label boldLabel(String text) {
    Label l = new Label(text);
    l.setStyle("-fx-font-weight: bold; -fx-text-fill: #d4af37;");
    return l;
  }

  private Label propLabel(String text) {
    Label l = new Label(text);
    l.getStyleClass().add("authoring-label");
    return l;
  }
}
