package oogasalad.view.authoring;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import oogasalad.model.authoring.CardEffect;
import oogasalad.model.authoring.MacroScopes;
import oogasalad.model.authoring.CardEffect.EffectDescriptor;

/**
 * Authoring panel for card effects. Lets users attach declarative effects to card ranks (e.g.
 * "Skip" → skipNext, "DrawTwo" → penaltyDraw with amount 2). These fire automatically when a card
 * of that rank is played.
 *
 * @author Michael Lei
 */
public class CardEffectsPanel extends VBox {

  private static final List<String> TRIGGER_OPTIONS = List.of("onPlay", "onDraw", "onDiscard");
  private static final List<String> EFFECT_TYPES = List.of(
      "skipNext", "reverseDirection", "penaltyDraw", "chooseColor",
      "setVar", "forceSwap", "addScore", "extraTurn");

  private static final Map<String, List<ParamSpec>> EFFECT_PARAMS = Map.of(
      "penaltyDraw", List.of(new ParamSpec("amount", "number", "2")),
      "setVar", List.of(
          new ParamSpec("variable", "text", ""),
          new ParamSpec("value", "text", "")),
      "addScore", List.of(new ParamSpec("amount", "number", "0")));

  private final Map<String, CardEffect> effects = new LinkedHashMap<>();
  private final ListView<String> rankList = new ListView<>();
  private final ComboBox<String> rankPicker = new ComboBox<>();
  private final VBox detailPane = new VBox(8);
  private Supplier<List<String>> rankSupplier = List::of;
  private boolean suppressWriteBack;

  public CardEffectsPanel() {
    getStyleClass().add("authoring-panel");
    setPadding(new Insets(20));
    setSpacing(12);

    Label heading = new Label("Card Effects");
    heading.getStyleClass().add("authoring-heading");

    Label hint = new Label(
        "Attach effects to card ranks. When a card of that rank is played, "
            + "its effects fire automatically (e.g. Skip → skip the next player).");
    hint.getStyleClass().add("authoring-hint");
    hint.setWrapText(true);

    HBox addRow = buildAddRow();
    HBox mainArea = buildMainArea();
    VBox.setVgrow(mainArea, Priority.ALWAYS);

    getChildren().addAll(heading, hint, addRow, mainArea);
  }

  /** Tab-scoped macros from {@code macros/cardEffects/}. */
  public void installMacros(Runnable markDirty) {
    HBox bar = new HBox(8, AuthoringMacroMenu.create(MacroScopes.CARD_EFFECTS, p -> {}));
    bar.setAlignment(Pos.CENTER_LEFT);
    getChildren().add(0, bar);
  }

  public void setRankSupplier(Supplier<List<String>> supplier) {
    this.rankSupplier = supplier;
  }

  // ── Load / Build ───────────────────────────────────────

  public void load(Map<String, CardEffect> cardEffects) {
    effects.clear();
    rankList.getItems().clear();
    detailPane.getChildren().clear();

    if (cardEffects != null) {
      effects.putAll(cardEffects);
      rankList.getItems().addAll(cardEffects.keySet());
    }
  }

  public Map<String, CardEffect> build() {
    return new LinkedHashMap<>(effects);
  }

  // ── UI Construction ────────────────────────────────────

  private HBox buildAddRow() {
    rankPicker.setEditable(true);
    rankPicker.setPromptText("Select or type a rank…");
    rankPicker.setPrefWidth(200);
    rankPicker.setOnShowing(e -> refreshRankPicker());

    Button addBtn = new Button("+ Add Rank Effect");
    addBtn.getStyleClass().addAll("action-btn", "btn-active");
    addBtn.setOnAction(e -> addRank());

    Button removeBtn = new Button("Remove");
    removeBtn.getStyleClass().add("action-btn");
    removeBtn.setOnAction(e -> removeSelectedRank());

    HBox row = new HBox(8, rankPicker, addBtn, removeBtn);
    row.setAlignment(Pos.CENTER_LEFT);
    return row;
  }

  private HBox buildMainArea() {
    rankList.setPrefWidth(180);
    rankList.setPrefHeight(300);
    rankList.getSelectionModel().selectedItemProperty().addListener(
        (obs, old, sel) -> showEffectsForRank(sel));

    ScrollPane scroll = new ScrollPane(detailPane);
    scroll.setFitToWidth(true);
    scroll.getStyleClass().add("step-editor-scroll");
    HBox.setHgrow(scroll, Priority.ALWAYS);

    detailPane.setPadding(new Insets(8));

    HBox area = new HBox(12, rankList, scroll);
    area.setAlignment(Pos.TOP_LEFT);
    return area;
  }

  // ── Add / Remove Ranks ─────────────────────────────────

  private void refreshRankPicker() {
    List<String> available = rankSupplier.get();
    String current = rankPicker.getEditor().getText();
    rankPicker.getItems().clear();
    for (String rank : available) {
      if (!effects.containsKey(rank)) {
        rankPicker.getItems().add(rank);
      }
    }
    rankPicker.getEditor().setText(current);
  }

  private void addRank() {
    String rank = rankPicker.getEditor().getText().trim();
    if (rank.isEmpty() || effects.containsKey(rank)) {
      return;
    }
    CardEffect ce = new CardEffect("onPlay", new ArrayList<>());
    effects.put(rank, ce);
    rankList.getItems().add(rank);
    rankList.getSelectionModel().select(rank);
    rankPicker.getEditor().clear();
  }

  private void removeSelectedRank() {
    String sel = rankList.getSelectionModel().getSelectedItem();
    if (sel != null) {
      effects.remove(sel);
      rankList.getItems().remove(sel);
      detailPane.getChildren().clear();
    }
  }

  // ── Detail Pane for Selected Rank ──────────────────────

  private void showEffectsForRank(String rank) {
    detailPane.getChildren().clear();
    if (rank == null || !effects.containsKey(rank)) {
      return;
    }
    CardEffect ce = effects.get(rank);

    Label title = new Label("Effects for: " + rank);
    title.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #d4af37;");

    ComboBox<String> triggerBox = new ComboBox<>();
    triggerBox.getItems().addAll(TRIGGER_OPTIONS);
    triggerBox.setValue(ce.trigger() != null ? ce.trigger() : "onPlay");
    triggerBox.valueProperty().addListener((obs, o, n) -> {
      if (!suppressWriteBack) {
        rebuildEffect(rank, n);
      }
    });

    HBox triggerRow = new HBox(8, propLabel("Trigger:"), triggerBox);
    triggerRow.setAlignment(Pos.CENTER_LEFT);

    detailPane.getChildren().addAll(title, triggerRow, new Separator());

    List<EffectDescriptor> descriptors = ce.effects() != null
        ? new ArrayList<>(ce.effects()) : new ArrayList<>();

    for (int i = 0; i < descriptors.size(); i++) {
      detailPane.getChildren().add(buildEffectRow(rank, descriptors, i));
    }

    Button addEffectBtn = new Button("+ Add Effect");
    addEffectBtn.getStyleClass().addAll("action-btn", "btn-active");
    addEffectBtn.setOnAction(e -> {
      descriptors.add(new EffectDescriptor("skipNext", Map.of()));
      effects.put(rank, new CardEffect(triggerBox.getValue(), new ArrayList<>(descriptors)));
      showEffectsForRank(rank);
    });

    detailPane.getChildren().add(addEffectBtn);
  }

  private VBox buildEffectRow(String rank, List<EffectDescriptor> descriptors, int index) {
    EffectDescriptor ed = descriptors.get(index);
    VBox card = new VBox(6);
    card.setPadding(new Insets(8));
    card.setStyle(
        "-fx-background-color: #1f3050; -fx-background-radius: 6; "
            + "-fx-border-color: #37474f; -fx-border-radius: 6;");

    ComboBox<String> typeBox = new ComboBox<>();
    typeBox.getItems().addAll(EFFECT_TYPES);
    typeBox.setValue(ed.type());
    typeBox.setPrefWidth(200);

    Label indexLabel = new Label("#" + (index + 1));
    indexLabel.setStyle("-fx-text-fill: #78909c; -fx-font-size: 12px;");

    Button removeBtn = new Button("✕");
    removeBtn.getStyleClass().add("action-btn");
    removeBtn.setStyle("-fx-text-fill: #ef5350; -fx-font-size: 12px;");
    removeBtn.setOnAction(e -> {
      descriptors.remove(index);
      saveDescriptors(rank, descriptors);
      showEffectsForRank(rank);
    });

    HBox header = new HBox(8, indexLabel, propLabel("Type:"), typeBox, removeBtn);
    header.setAlignment(Pos.CENTER_LEFT);

    VBox paramsBox = new VBox(4);
    buildParamFields(paramsBox, ed, descriptors, index, rank);

    typeBox.valueProperty().addListener((obs, oldType, newType) -> {
      Map<String, Object> defaultParams = new LinkedHashMap<>();
      List<ParamSpec> specs = EFFECT_PARAMS.getOrDefault(newType, List.of());
      for (ParamSpec spec : specs) {
        defaultParams.put(spec.name, spec.defaultVal);
      }
      descriptors.set(index, new EffectDescriptor(newType, defaultParams));
      saveDescriptors(rank, descriptors);
      paramsBox.getChildren().clear();
      buildParamFields(paramsBox, descriptors.get(index), descriptors, index, rank);
    });

    card.getChildren().addAll(header, paramsBox);
    return card;
  }

  private void buildParamFields(VBox container, EffectDescriptor ed,
      List<EffectDescriptor> descriptors, int index, String rank) {
    List<ParamSpec> specs = EFFECT_PARAMS.getOrDefault(ed.type(), List.of());
    if (specs.isEmpty() && (ed.params() == null || ed.params().isEmpty())) {
      Label noParams = new Label("No parameters needed");
      noParams.setStyle("-fx-text-fill: #78909c; -fx-font-size: 11px;");
      container.getChildren().add(noParams);
      return;
    }

    GridPane grid = new GridPane();
    grid.setHgap(10);
    grid.setVgap(6);

    if (!specs.isEmpty()) {
      int row = 0;
      for (ParamSpec spec : specs) {
        Label label = propLabel(spec.name + ":");
        Object currentVal = ed.params() != null ? ed.params().get(spec.name) : null;

        if ("number".equals(spec.type)) {
          int numVal = 0;
          if (currentVal instanceof Number n) {
            numVal = n.intValue();
          } else {
            try {
              numVal = Integer.parseInt(spec.defaultVal);
            } catch (NumberFormatException ignored) {
              // keep 0
            }
          }
          Spinner<Integer> spinner = new Spinner<>();
          spinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 99, numVal));
          spinner.setEditable(true);
          spinner.setPrefWidth(100);
          spinner.valueProperty().addListener((obs, o, n) -> {
            updateParam(descriptors, index, rank, spec.name, n);
          });
          grid.addRow(row++, label, spinner);
        } else {
          String strVal = currentVal != null ? String.valueOf(currentVal) : spec.defaultVal;
          TextField field = new TextField(strVal);
          field.getStyleClass().add("step-field");
          field.setPrefWidth(160);
          field.textProperty().addListener((obs, o, n) -> {
            updateParam(descriptors, index, rank, spec.name, n);
          });
          grid.addRow(row++, label, field);
        }
      }
    } else if (ed.params() != null) {
      int row = 0;
      for (Map.Entry<String, Object> pe : ed.params().entrySet()) {
        Label label = propLabel(pe.getKey() + ":");
        TextField field = new TextField(String.valueOf(pe.getValue()));
        field.getStyleClass().add("step-field");
        field.setPrefWidth(160);
        String key = pe.getKey();
        field.textProperty().addListener((obs, o, n) -> {
          updateParam(descriptors, index, rank, key, n);
        });
        grid.addRow(row++, label, field);
      }
    }

    container.getChildren().add(grid);
  }

  private void updateParam(List<EffectDescriptor> descriptors, int index,
      String rank, String key, Object value) {
    if (suppressWriteBack) {
      return;
    }
    EffectDescriptor old = descriptors.get(index);
    Map<String, Object> newParams = new LinkedHashMap<>(
        old.params() != null ? old.params() : Map.of());
    newParams.put(key, value);
    descriptors.set(index, new EffectDescriptor(old.type(), newParams));
    saveDescriptors(rank, descriptors);
  }

  private void saveDescriptors(String rank, List<EffectDescriptor> descriptors) {
    CardEffect existing = effects.get(rank);
    String trigger = existing != null && existing.trigger() != null ? existing.trigger() : "onPlay";
    effects.put(rank, new CardEffect(trigger, new ArrayList<>(descriptors)));
  }

  private void rebuildEffect(String rank, String newTrigger) {
    CardEffect existing = effects.get(rank);
    List<EffectDescriptor> descs = existing != null && existing.effects() != null
        ? existing.effects() : List.of();
    effects.put(rank, new CardEffect(newTrigger, new ArrayList<>(descs)));
  }

  // ── Helpers ────────────────────────────────────────────

  private Label propLabel(String text) {
    Label l = new Label(text);
    l.getStyleClass().add("authoring-label");
    l.setMinWidth(70);
    return l;
  }

  private record ParamSpec(String name, String type, String defaultVal) {}
}
