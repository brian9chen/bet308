package oogasalad.view.authoring;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import oogasalad.model.authoring.CardEffect;
import oogasalad.model.authoring.CardEffect.EffectDescriptor;
import oogasalad.model.authoring.macro.MacroScopes;
import oogasalad.model.authoring.macro.MacroSelection;
import oogasalad.model.engine.effects.CardEffectRegistry;
import oogasalad.view.authoring.expression.ExpressionBuilder;
import oogasalad.view.authoring.macro.AuthoringMacroMenu;
import oogasalad.view.authoring.macro.CardEffectMacroApplier;
import oogasalad.model.engine.effects.CardEffectTrigger;
import oogasalad.model.engine.effects.CardEffectTypeDescriptor;
import oogasalad.model.engine.effects.CardEffectValidator;
import oogasalad.model.engine.effects.ParamSpec;
import oogasalad.view.authoring.tutorial.AuthoringTutorial;

/**
 * Authoring panel for card effects. Lets users attach declarative effects to card ranks (e.g.
 * "Skip" → skipNext, "DrawTwo" → penaltyDraw with amount 2). These fire automatically when a card
 * of that rank is played / drawn / discarded depending on the chosen trigger.
 *
 * <p>Phase D refactor: the panel no longer hardcodes the list of effect types or their parameters.
 * Both come from a {@link CardEffectRegistry} and the {@link CardEffectTypeDescriptor}s its
 * handlers expose, so adding a new built-in handler automatically makes it available in the
 * authoring UI without further code changes here. Authored descriptors are validated through
 * {@link CardEffectValidator} and any errors are surfaced inline.
 *
 * @author Michael Lei
 * @author Lydia Jung
 */
public class CardEffectsPanel extends VBox {

  private static final int PANEL_EDGE_INSET = 20;
  private static final int PANEL_MAIN_V_SPACING = 12;
  private static final int DETAIL_PANE_V_SPACING = 8;

  private final CardEffectRegistry registry;
  private final CardEffectValidator validator;
  private final List<CardEffectTypeDescriptor> descriptors;

  private final Map<String, CardEffect> effects = new LinkedHashMap<>();
  private final ListView<String> rankList = new ListView<>();
  private final ComboBox<String> rankPicker = new ComboBox<>();
  private final VBox detailPane = new VBox(DETAIL_PANE_V_SPACING);
  private Supplier<List<String>> rankSupplier = List::of;
  private boolean suppressWriteBack;

  /** Convenience constructor using {@link CardEffectRegistry#withBuiltins()}. */
  public CardEffectsPanel() {
    this(CardEffectRegistry.withBuiltins());
  }

  /**
   * @param registry catalog of available effect handlers; the UI exposes exactly these types and
   *     uses their {@link ParamSpec}s to render parameter inputs and validate values.
   */
  public CardEffectsPanel(CardEffectRegistry registry) {
    this.registry = Objects.requireNonNull(registry, "registry");
    this.validator = new CardEffectValidator(registry);
    this.descriptors = new ArrayList<>(registry.descriptors());
    this.descriptors.sort(Comparator.comparing(CardEffectTypeDescriptor::displayName));

    getStyleClass().add("authoring-panel");
    setPadding(new Insets(PANEL_EDGE_INSET));
    setSpacing(PANEL_MAIN_V_SPACING);

    Label heading = new Label("Card Effects");
    heading.getStyleClass().add("authoring-heading");
    AuthoringTutorial.register(heading, "authoring.tutorial.cardEffects.heading");

    Label hint = new Label(
        "Attach effects to card ranks. When a card of that rank is played/drawn/discarded, "
            + "its effects fire automatically (e.g. Skip → skip the next player).");
    hint.getStyleClass().add("authoring-hint");
    hint.setWrapText(true);
    AuthoringTutorial.register(hint, "authoring.tutorial.cardEffects.hint");

    HBox addRow = buildAddRow();
    HBox mainArea = buildMainArea();
    VBox.setVgrow(mainArea, Priority.ALWAYS);

    getChildren().addAll(heading, hint, addRow, mainArea);
  }

  /** Tab-scoped macros from {@code macros/cardEffects/}. */
  public void installMacros(Runnable markDirty) {
    Runnable safeDirty = markDirty != null ? markDirty : () -> {};
    HBox bar = new HBox(8, AuthoringMacroMenu.create(MacroScopes.CARD_EFFECTS,
        sel -> applyMacro(sel, safeDirty)));
    bar.setAlignment(Pos.CENTER_LEFT);
    getChildren().add(0, bar);
  }

  private void applyMacro(MacroSelection selection, Runnable markDirty) {
    try (InputStream in = getClass().getResourceAsStream(selection.fullClasspath())) {
      if (in == null) {
        throw new IOException("Resource not found: " + selection.fullClasspath());
      }
      CardEffectMacroApplier.apply(in, this);
      markDirty.run();
    } catch (IOException ex) {
      Alert alert = new Alert(Alert.AlertType.ERROR);
      alert.setTitle("Macro failed");
      alert.setHeaderText(null);
      alert.setContentText(ex.getMessage());
      alert.showAndWait();
    }
  }

  /**
   * Adds (or replaces by rank) every entry in {@code more} into the panel's current effects map
   * without clearing existing entries. The selected rank's detail view is refreshed when its
   * effects are touched.
   */
  public void merge(Map<String, CardEffect> more) {
    if (more == null || more.isEmpty()) {
      return;
    }
    String selected = rankList.getSelectionModel().getSelectedItem();
    for (Map.Entry<String, CardEffect> entry : more.entrySet()) {
      String rank = entry.getKey();
      boolean isNew = !effects.containsKey(rank);
      effects.put(rank, entry.getValue());
      if (isNew) {
        rankList.getItems().add(rank);
      }
    }
    if (selected != null && more.containsKey(selected)) {
      showEffectsForRank(selected);
    }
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

  /**
   * Returns all validation errors across every authored rank, prefixed with the rank name. Empty
   * when every descriptor passes {@link CardEffectValidator}. Useful for tab-level "save guards"
   * and for tests.
   */
  public List<String> validationErrors() {
    List<String> all = new ArrayList<>();
    for (Map.Entry<String, CardEffect> e : effects.entrySet()) {
      String rank = e.getKey();
      CardEffect ce = e.getValue();
      Optional<CardEffectTrigger> trigger = CardEffectTrigger.fromJsonName(
          ce.trigger() == null ? "" : ce.trigger());
      if (ce.trigger() != null && !ce.trigger().isBlank() && trigger.isEmpty()) {
        all.add("[" + rank + "] unknown trigger '" + ce.trigger() + "'");
      }
      List<EffectDescriptor> descs = ce.effects() == null ? List.of() : ce.effects();
      for (int i = 0; i < descs.size(); i++) {
        EffectDescriptor d = descs.get(i);
        for (String err : validator.errors(d)) {
          all.add("[" + rank + " #" + (i + 1) + "] " + err);
        }
        trigger.ifPresent(t -> {
          CardEffectTypeDescriptor td = registry.find(d.type())
              .map(h -> h.describe()).orElse(null);
          if (td != null && !td.supports(t)) {
            all.add("[" + rank + "] effect '" + d.type() + "' does not support trigger '"
                + t.jsonName() + "'");
          }
        });
      }
    }
    return all;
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
    AuthoringTutorial.register(addBtn, "authoring.tutorial.cardEffects.addRank");

    Button removeBtn = new Button("Remove");
    removeBtn.getStyleClass().add("action-btn");
    removeBtn.setOnAction(e -> removeSelectedRank());
    AuthoringTutorial.register(removeBtn, "authoring.tutorial.cardEffects.removeRank");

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
    CardEffect ce = new CardEffect(CardEffectTrigger.ON_PLAY.jsonName(), new ArrayList<>());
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
    AuthoringTutorial.register(title, "authoring.tutorial.cardEffects.effectsForRank");

    String currentTriggerName = ce.trigger() != null ? ce.trigger()
        : CardEffectTrigger.ON_PLAY.jsonName();
    ComboBox<String> triggerBox = new ComboBox<>();
    for (CardEffectTrigger t : CardEffectTrigger.values()) {
      triggerBox.getItems().add(t.jsonName());
    }
    triggerBox.setValue(currentTriggerName);
    triggerBox.valueProperty().addListener((obs, o, n) -> {
      if (!suppressWriteBack) {
        rebuildEffect(rank, n);
        showEffectsForRank(rank);
      }
    });

    HBox triggerRow = new HBox(8, propLabel("Trigger:"), triggerBox);
    triggerRow.setAlignment(Pos.CENTER_LEFT);

    detailPane.getChildren().addAll(title, triggerRow, new Separator());

    List<EffectDescriptor> descriptorList = ce.effects() != null
        ? new ArrayList<>(ce.effects()) : new ArrayList<>();

    CardEffectTrigger currentTrigger = CardEffectTrigger.fromJsonName(currentTriggerName)
        .orElse(CardEffectTrigger.ON_PLAY);

    for (int i = 0; i < descriptorList.size(); i++) {
      detailPane.getChildren().add(
          buildEffectRow(rank, descriptorList, i, currentTrigger));
    }

    Button addEffectBtn = new Button("+ Add Effect");
    addEffectBtn.getStyleClass().addAll("action-btn", "btn-active");
    AuthoringTutorial.register(addEffectBtn, "authoring.tutorial.cardEffects.addEffect");
    addEffectBtn.setOnAction(e -> {
      CardEffectTypeDescriptor first = firstCompatibleDescriptor(currentTrigger)
          .orElseGet(() -> descriptors.isEmpty() ? null : descriptors.get(0));
      if (first == null) {
        return;
      }
      descriptorList.add(new EffectDescriptor(first.id(), defaultParamsFor(first)));
      effects.put(rank, new CardEffect(triggerBox.getValue(), new ArrayList<>(descriptorList)));
      showEffectsForRank(rank);
    });

    detailPane.getChildren().add(addEffectBtn);
  }

  private VBox buildEffectRow(String rank, List<EffectDescriptor> descriptorList, int index,
      CardEffectTrigger trigger) {
    EffectDescriptor ed = descriptorList.get(index);
    VBox card = new VBox(6);
    card.setPadding(new Insets(8));
    card.setStyle(
        "-fx-background-color: #1f3050; -fx-background-radius: 6; "
            + "-fx-border-color: #37474f; -fx-border-radius: 6;");

    ComboBox<String> typeBox = buildTypeBox(trigger, ed.type());
    typeBox.setPrefWidth(220);

    Label indexLabel = new Label("#" + (index + 1));
    indexLabel.setStyle("-fx-text-fill: #78909c; -fx-font-size: 12px;");
    AuthoringTutorial.register(indexLabel, "authoring.tutorial.cardEffects.effectIndex");

    Button removeBtn = new Button("✕");
    removeBtn.getStyleClass().add("action-btn");
    removeBtn.setStyle("-fx-text-fill: #ef5350; -fx-font-size: 12px;");
    removeBtn.setOnAction(e -> {
      descriptorList.remove(index);
      saveDescriptors(rank, descriptorList);
      showEffectsForRank(rank);
    });

    HBox header = new HBox(8, indexLabel, propLabel("Type:"), typeBox, removeBtn);
    header.setAlignment(Pos.CENTER_LEFT);

    VBox paramsBox = new VBox(4);
    Label errorLabel = new Label();
    errorLabel.setWrapText(true);
    errorLabel.getStyleClass().add("authoring-error");
    errorLabel.setStyle("-fx-text-fill: #ef5350; -fx-font-size: 11px;");
    errorLabel.setVisible(false);
    errorLabel.setManaged(false);

    buildParamFields(paramsBox, ed, descriptorList, index, rank, errorLabel, trigger);
    refreshErrorLabel(errorLabel, descriptorList.get(index), trigger);

    typeBox.valueProperty().addListener((obs, oldType, newType) -> {
      if (newType == null || newType.equals(oldType)) {
        return;
      }
      CardEffectTypeDescriptor td = registry.require(newType).describe();
      descriptorList.set(index, new EffectDescriptor(newType, defaultParamsFor(td)));
      saveDescriptors(rank, descriptorList);
      paramsBox.getChildren().clear();
      buildParamFields(paramsBox, descriptorList.get(index), descriptorList, index, rank,
          errorLabel, trigger);
      refreshErrorLabel(errorLabel, descriptorList.get(index), trigger);
    });

    card.getChildren().addAll(header, paramsBox, errorLabel);
    return card;
  }

  private ComboBox<String> buildTypeBox(CardEffectTrigger trigger, String currentValue) {
    ObservableList<String> ids = FXCollections.observableArrayList();
    for (CardEffectTypeDescriptor td : descriptors) {
      if (td.supports(trigger)) {
        ids.add(td.id());
      }
    }
    if (currentValue != null && !ids.contains(currentValue)) {
      ids.add(0, currentValue); // keep stale/incompatible value visible so the error is obvious
    }
    ComboBox<String> box = new ComboBox<>(ids);
    box.setValue(currentValue);
    box.setCellFactory(lv -> typeListCell());
    box.setButtonCell(typeListCell());
    return box;
  }

  private ListCell<String> typeListCell() {
    return new ListCell<>() {
      @Override
      protected void updateItem(String id, boolean empty) {
        super.updateItem(id, empty);
        if (empty || id == null) {
          setText(null);
          setTooltip(null);
          return;
        }
        Optional<CardEffectTypeDescriptor> td = registry.find(id).map(h -> h.describe());
        setText(td.map(CardEffectTypeDescriptor::displayName).orElse(id));
        td.ifPresent(d -> setTooltip(new Tooltip(d.description())));
      }
    };
  }

  private Optional<CardEffectTypeDescriptor> firstCompatibleDescriptor(CardEffectTrigger trigger) {
    for (CardEffectTypeDescriptor td : descriptors) {
      if (td.supports(trigger)) {
        return Optional.of(td);
      }
    }
    return Optional.empty();
  }

  private static Map<String, Object> defaultParamsFor(CardEffectTypeDescriptor td) {
    Map<String, Object> params = new LinkedHashMap<>();
    for (ParamSpec spec : td.params()) {
      if (spec.defaultValue() != null) {
        params.put(spec.name(), spec.defaultValue());
      }
    }
    return params;
  }

  private void buildParamFields(VBox container, EffectDescriptor ed,
      List<EffectDescriptor> descriptorList, int index, String rank, Label errorLabel,
      CardEffectTrigger trigger) {
    container.getChildren().clear();

    CardEffectTypeDescriptor td = registry.find(ed.type()).map(h -> h.describe()).orElse(null);
    if (td == null) {
      Label unknown = new Label("Unknown effect type — pick a valid type above.");
      unknown.setStyle("-fx-text-fill: #ef5350; -fx-font-size: 11px;");
      container.getChildren().add(unknown);
      return;
    }
    if (td.params().isEmpty()) {
      Label noParams = new Label("No parameters needed");
      noParams.setStyle("-fx-text-fill: #78909c; -fx-font-size: 11px;");
      container.getChildren().add(noParams);
      return;
    }

    GridPane grid = new GridPane();
    grid.setHgap(10);
    grid.setVgap(6);

    int row = 0;
    for (ParamSpec spec : td.params()) {
      Label label = propLabel(spec.name() + (spec.required() ? " *" : "") + ":");
      if (!spec.description().isBlank()) {
        label.setTooltip(new Tooltip(spec.description()));
      }
      Object currentVal = ed.params() != null ? ed.params().get(spec.name()) : null;
      javafx.scene.Node control = buildControlFor(spec, currentVal,
          newValue -> updateParam(descriptorList, index, rank, spec.name(), newValue,
              errorLabel, trigger));
      grid.addRow(row++, label, control);
    }

    container.getChildren().add(grid);
  }

  private javafx.scene.Node buildControlFor(ParamSpec spec, Object currentVal,
      java.util.function.Consumer<Object> onChange) {
    return switch (spec.type()) {
      case NUMBER -> {
        int numVal = coerceInt(currentVal, coerceInt(spec.defaultValue(), 0));
        Spinner<Integer> spinner = new Spinner<>();
        spinner.setValueFactory(
            new SpinnerValueFactory.IntegerSpinnerValueFactory(-999, 999, numVal));
        spinner.setEditable(true);
        spinner.setPrefWidth(110);
        spinner.valueProperty().addListener((obs, o, n) -> onChange.accept(n));
        yield spinner;
      }
      case BOOLEAN -> {
        boolean boolVal = coerceBoolean(currentVal,
            coerceBoolean(spec.defaultValue(), false));
        CheckBox cb = new CheckBox();
        cb.setSelected(boolVal);
        cb.selectedProperty().addListener((obs, o, n) -> onChange.accept(n));
        yield cb;
      }
      case ENUM -> {
        ComboBox<String> combo = new ComboBox<>();
        combo.getItems().addAll(spec.enumValues());
        String strVal = currentVal != null ? String.valueOf(currentVal)
            : (spec.defaultValue() != null ? String.valueOf(spec.defaultValue()) : null);
        if (strVal != null && !combo.getItems().contains(strVal)) {
          combo.getItems().add(0, strVal);
        }
        combo.setValue(strVal);
        combo.valueProperty().addListener((obs, o, n) -> onChange.accept(n));
        yield combo;
      }
      case EXPRESSION -> {
        String strVal = currentVal != null ? String.valueOf(currentVal)
            : (spec.defaultValue() != null ? String.valueOf(spec.defaultValue()) : "");
        TextField field = new TextField(strVal);
        field.getStyleClass().add("step-field");
        field.setPrefWidth(160);
        field.textProperty().addListener((obs, o, n) -> onChange.accept(n));
        Button fxButton = new Button("fx");
        fxButton.getStyleClass().add("step-small-btn");
        fxButton.setTooltip(new Tooltip("Open expression builder"));
        fxButton.setOnAction(e -> openExpressionBuilder(field));
        HBox row = new HBox(6, field, fxButton);
        row.setAlignment(Pos.CENTER_LEFT);
        yield row;
      }
      case TEXT, VARIABLE_REF, ZONE_REF -> {
        String strVal = currentVal != null ? String.valueOf(currentVal)
            : (spec.defaultValue() != null ? String.valueOf(spec.defaultValue()) : "");
        TextField field = new TextField(strVal);
        field.getStyleClass().add("step-field");
        field.setPrefWidth(180);
        field.textProperty().addListener((obs, o, n) -> onChange.accept(n));
        yield field;
      }
    };
  }

  private void openExpressionBuilder(TextField targetField) {
    ExpressionBuilder builder = new ExpressionBuilder();
    builder.setExpression(targetField.getText());
    Dialog<String> dialog = new Dialog<>();
    dialog.setTitle("Expression Builder");
    dialog.setHeaderText(null);
    dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
    ScrollPane scroll = new ScrollPane(builder);
    scroll.setFitToWidth(true);
    scroll.setPrefSize(640, 480);
    dialog.getDialogPane().setContent(scroll);
    Scene ownerScene = getScene();
    if (ownerScene != null) {
      dialog.initOwner(ownerScene.getWindow());
    }
    dialog.setResultConverter(bt -> bt == ButtonType.OK ? builder.getExpression() : null);
    dialog.showAndWait().ifPresent(expr -> {
      if (expr != null) {
        targetField.setText(expr);
      }
    });
  }

  private static int coerceInt(Object value, int fallback) {
    if (value instanceof Number n) {
      return n.intValue();
    }
    if (value instanceof String s) {
      try {
        return Integer.parseInt(s.trim());
      } catch (NumberFormatException e) {
        return fallback;
      }
    }
    return fallback;
  }

  private static boolean coerceBoolean(Object value, boolean fallback) {
    if (value instanceof Boolean b) {
      return b;
    }
    if (value instanceof String s) {
      return Boolean.parseBoolean(s.trim());
    }
    return fallback;
  }

  private void updateParam(List<EffectDescriptor> descriptorList, int index,
      String rank, String key, Object value, Label errorLabel, CardEffectTrigger trigger) {
    if (suppressWriteBack) {
      return;
    }
    EffectDescriptor old = descriptorList.get(index);
    Map<String, Object> newParams = new LinkedHashMap<>(
        old.params() != null ? old.params() : Map.of());
    if (value == null) {
      newParams.remove(key);
    } else {
      newParams.put(key, value);
    }
    EffectDescriptor updated = new EffectDescriptor(old.type(), newParams);
    descriptorList.set(index, updated);
    saveDescriptors(rank, descriptorList);
    refreshErrorLabel(errorLabel, updated, trigger);
  }

  private void refreshErrorLabel(Label errorLabel, EffectDescriptor descriptor,
      CardEffectTrigger trigger) {
    List<String> errs = new ArrayList<>(validator.errors(descriptor));
    CardEffectTypeDescriptor td = registry.find(descriptor.type())
        .map(h -> h.describe()).orElse(null);
    if (td != null && !td.supports(trigger)) {
      errs.add("'" + descriptor.type() + "' does not support trigger '"
          + trigger.jsonName() + "'");
    }
    if (errs.isEmpty()) {
      errorLabel.setText("");
      errorLabel.setVisible(false);
      errorLabel.setManaged(false);
    } else {
      errorLabel.setText(String.join("\n", errs));
      errorLabel.setVisible(true);
      errorLabel.setManaged(true);
    }
  }

  private void saveDescriptors(String rank, List<EffectDescriptor> descriptorList) {
    CardEffect existing = effects.get(rank);
    String trigger = existing != null && existing.trigger() != null
        ? existing.trigger() : CardEffectTrigger.ON_PLAY.jsonName();
    effects.put(rank, new CardEffect(trigger, new ArrayList<>(descriptorList)));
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
    AuthoringTutorial.register(l, "authoring.tutorial.cardEffects.detailLabel");
    return l;
  }
}
