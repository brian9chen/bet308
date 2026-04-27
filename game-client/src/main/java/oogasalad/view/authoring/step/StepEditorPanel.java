package oogasalad.view.authoring.step;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import oogasalad.model.authoring.Step;
import oogasalad.view.authoring.expression.ConditionBuilderPanel;
import oogasalad.view.authoring.expression.ExpressionAutocomplete;

/**
 * Block-based visual editor for game steps. Each {@link Step} subtype renders as a draggable,
 * nestable block. Uses the action schema to present typed dropdowns for action names and
 * parameters.
 *
 * @author Michael Lei
 */
public class StepEditorPanel extends VBox {

  private final VBox stepsContainer = new VBox(4);
  private final ExpressionAutocomplete expressionAutocomplete = new ExpressionAutocomplete();
  private final Map<String, JsonObject> actionSchema = new LinkedHashMap<>();
  private final List<String> sortedActionNames = new ArrayList<>();

  private List<Step> currentSteps = new ArrayList<>();
  private Consumer<List<Step>> onStepsChanged;
  private Supplier<StepEditorContext> contextSupplier = StepEditorContext::empty;

  public StepEditorPanel() {
    getStyleClass().add("step-editor");
    setSpacing(8);
    setPadding(new Insets(8));

    loadActionSchema();

    HBox addToolbar = buildAddToolbar();

    ScrollPane scroll = new ScrollPane(stepsContainer);
    scroll.setFitToWidth(true);
    scroll.getStyleClass().add("step-editor-scroll");
    VBox.setVgrow(scroll, Priority.ALWAYS);

    getChildren().addAll(addToolbar, scroll);
  }

  public void setContextSupplier(Supplier<StepEditorContext> supplier) {
    this.contextSupplier = supplier;
  }

  /**
   * Loads steps for editing. The callback is invoked whenever steps are modified.
   */
  public void loadSteps(List<Step> steps, Consumer<List<Step>> onChange) {
    this.currentSteps = steps != null ? new ArrayList<>(steps) : new ArrayList<>();
    this.onStepsChanged = onChange;
    refreshView();
  }

  private void loadActionSchema() {
    try (InputStream is = getClass().getResourceAsStream("/schemas/action_schema.json")) {
      if (is != null) {
        JsonObject root = JsonParser.parseReader(
            new InputStreamReader(is, StandardCharsets.UTF_8)).getAsJsonObject();
        for (String name : root.keySet()) {
          actionSchema.put(name, root.getAsJsonObject(name));
          sortedActionNames.add(name);
        }
      }
    } catch (Exception ignored) {
      // Graceful fallback — user can still type action names manually
    }
  }

  private StepEditorContext ctx() {
    return contextSupplier.get();
  }

  // ── Toolbar ───────────────────────────────────────────

  private HBox buildAddToolbar() {
    ComboBox<String> typeSelector = new ComboBox<>();
    typeSelector.getItems().addAll("Action", "If", "ForEach", "While", "Call");
    typeSelector.setValue("Action");
    typeSelector.getStyleClass().add("step-type-selector");

    Button addBtn = new Button("+ Add Step");
    addBtn.getStyleClass().addAll("action-btn", "btn-active");
    addBtn.setOnAction(e -> {
      Step newStep = createDefaultStep(typeSelector.getValue());
      currentSteps.add(newStep);
      notifyChanged();
      refreshView();
    });

    HBox toolbar = new HBox(8, typeSelector, addBtn);
    toolbar.setAlignment(Pos.CENTER_LEFT);
    return toolbar;
  }

  // ── Render ────────────────────────────────────────────

  private void refreshView() {
    stepsContainer.getChildren().clear();
    for (int i = 0; i < currentSteps.size(); i++) {
      stepsContainer.getChildren().add(buildStepBlock(currentSteps, i));
    }
  }

  private Node buildStepBlock(List<Step> parentList, int index) {
    Step step = parentList.get(index);
    return switch (step) {
      case Step.Action a -> buildActionBlock(parentList, index, a);
      case Step.If ifStep -> buildIfBlock(parentList, index, ifStep);
      case Step.ForEach forEach -> buildForEachBlock(parentList, index, forEach);
      case Step.While whileStep -> buildWhileBlock(parentList, index, whileStep);
      case Step.Call call -> buildCallBlock(parentList, index, call);
    };
  }

  // ── Action Block ──────────────────────────────────────

  private Node buildActionBlock(List<Step> parentList, int index, Step.Action action) {
    VBox block = new VBox(4);
    block.getStyleClass().addAll("step-block", "step-action");
    block.setPadding(new Insets(6, 10, 6, 10));

    ComboBox<String> actionNameBox = new ComboBox<>();
    actionNameBox.setEditable(true);
    actionNameBox.getItems().addAll(sortedActionNames);
    actionNameBox.setValue(action.action());
    actionNameBox.setMaxWidth(Double.MAX_VALUE);
    actionNameBox.getStyleClass().add("step-field");

    VBox paramsBox = new VBox(2);

    Runnable rebuildParams = () -> {
      String selectedAction = actionNameBox.getValue();
      Step.Action current = (Step.Action) parentList.get(index);
      Map<String, Object> currentParams = new LinkedHashMap<>(current.params());
      JsonObject schemaDef = actionSchema.get(selectedAction);

      paramsBox.getChildren().clear();

      if (schemaDef != null && schemaDef.has("params")) {
        for (JsonElement el : schemaDef.getAsJsonArray("params")) {
          JsonObject paramDef = el.getAsJsonObject();
          String paramName = paramDef.get("name").getAsString();
          String paramType = paramDef.get("type").getAsString();
          Object existingValue = currentParams.remove(paramName);
          String valueStr = existingValue != null ? String.valueOf(existingValue) : "";

          boolean required = paramDef.has("required") && paramDef.get("required").getAsBoolean();
          if (!valueStr.isEmpty() || required) {
            Node field = buildTypedParamField(
                paramName, paramType, paramDef, valueStr, parentList, index, actionNameBox);
            paramsBox.getChildren().add(field);
          }
        }
      }

      for (Map.Entry<String, Object> extra : currentParams.entrySet()) {
        paramsBox.getChildren().add(
            buildFreeformParamRow(extra.getKey(), String.valueOf(extra.getValue()),
                parentList, index, actionNameBox));
      }
    };

    actionNameBox.valueProperty().addListener((obs, old, val) -> {
      Step.Action current = (Step.Action) parentList.get(index);
      if (val != null && !val.equals(old)) {
        JsonObject schemaDef = actionSchema.get(val);
        Map<String, Object> params;
        if (!val.equals(current.action()) && schemaDef != null && schemaDef.has("params")) {
          params = buildDefaultParams(schemaDef);
        } else {
          params = current.params();
        }
        parentList.set(index, new Step.Action(val, params));
        notifyChanged();
        rebuildParams.run();
      }
    });

    Button addParamBtn = new Button("+ Param");
    addParamBtn.getStyleClass().add("step-small-btn");
    addParamBtn.setOnAction(e -> {
      Step.Action current = (Step.Action) parentList.get(index);
      JsonObject schemaDef = actionSchema.get(current.action());
      String newKey = findNextMissingParam(schemaDef, current.params());
      Map<String, Object> newParams = new LinkedHashMap<>(current.params());
      newParams.put(newKey, defaultForSchemaParam(schemaDef, newKey));
      parentList.set(index, new Step.Action(current.action(), newParams));
      notifyChanged();
      rebuildParams.run();
    });

    rebuildParams.run();

    HBox header = buildBlockHeader("ACTION: " + action.action(), parentList, index);
    block.getChildren().addAll(header, actionNameBox, paramsBox, addParamBtn);
    return block;
  }

  private Node buildTypedParamField(String paramName, String paramType, JsonObject paramDef,
      String currentValue, List<Step> parentList, int index, ComboBox<String> actionNameBox) {
    HBox row = new HBox(6);
    row.setAlignment(Pos.CENTER_LEFT);
    Label keyLabel = new Label(paramName + ":");
    keyLabel.getStyleClass().add("step-param-key");
    keyLabel.setMinWidth(80);

    Consumer<Object> onChange = v -> updateParam(parentList, index, actionNameBox, paramName, v);

    Node valueControl = switch (paramType) {
      case "zone" -> makeLabeledComboBox(currentValue, this::buildZoneItems, onChange);
      case "deck" -> makeLabeledComboBox(currentValue, this::buildDeckItems, onChange);
      case "pool" -> makeLabeledComboBox(currentValue, this::buildPoolItems, onChange);
      case "player" -> makeLabeledComboBox(currentValue, this::buildPlayerItems, onChange);
      case "phase" -> makeLabeledComboBox(currentValue, this::buildPhaseItems, onChange);
      case "enum" -> {
        List<String> values = new ArrayList<>();
        if (paramDef.has("values")) {
          for (JsonElement v : paramDef.getAsJsonArray("values")) {
            values.add(v.getAsString());
          }
        }
        yield makeFixedComboBox(currentValue, values, onChange);
      }
      case "cardProp" -> makeFixedComboBox(currentValue, List.of("rank", "suit", "color"),
          onChange);
      case "expression" -> {
        TextField tf = new TextField(currentValue);
        tf.getStyleClass().addAll("step-field", "step-expression-field");
        expressionAutocomplete.attachTo(tf);
        tf.textProperty().addListener((obs, o, v) -> onChange.accept(v));
        HBox.setHgrow(tf, Priority.ALWAYS);
        yield tf;
      }
      case "number" -> makeNumberField(currentValue, onChange);
      case "variable" -> {
        TextField tf = new TextField(currentValue);
        tf.setPromptText("Variable name");
        tf.getStyleClass().add("step-field");
        tf.textProperty().addListener((obs, o, v) -> onChange.accept(v));
        HBox.setHgrow(tf, Priority.ALWAYS);
        yield tf;
      }
      default -> {
        TextField tf = new TextField(currentValue);
        tf.getStyleClass().add("step-field");
        tf.textProperty().addListener((obs, o, v) -> onChange.accept(parseValue(v)));
        HBox.setHgrow(tf, Priority.ALWAYS);
        yield tf;
      }
    };

    row.getChildren().addAll(keyLabel, valueControl);
    return row;
  }

  private void updateParam(List<Step> parentList, int index,
      ComboBox<String> actionNameBox, String paramName, Object value) {
    Step.Action current = (Step.Action) parentList.get(index);
    Map<String, Object> newParams = new LinkedHashMap<>(current.params());
    newParams.put(paramName, value);
    parentList.set(index, new Step.Action(actionNameBox.getValue(), newParams));
    notifyChanged();
  }

  private HBox buildFreeformParamRow(String key, String value,
      List<Step> parentList, int index, ComboBox<String> actionNameBox) {
    HBox row = new HBox(6);
    row.setAlignment(Pos.CENTER_LEFT);
    Label keyLabel = new Label(key + ":");
    keyLabel.getStyleClass().add("step-param-key");
    keyLabel.setMinWidth(80);
    TextField valueField = new TextField(value);
    valueField.getStyleClass().add("step-field");
    HBox.setHgrow(valueField, Priority.ALWAYS);
    valueField.textProperty().addListener((obs, o, v) ->
        updateParam(parentList, index, actionNameBox, key, parseValue(v)));
    row.getChildren().addAll(keyLabel, valueField);
    return row;
  }

  private Map<String, Object> buildDefaultParams(JsonObject schemaDef) {
    Map<String, Object> params = new LinkedHashMap<>();
    if (schemaDef != null && schemaDef.has("params")) {
      for (JsonElement el : schemaDef.getAsJsonArray("params")) {
        JsonObject p = el.getAsJsonObject();
        boolean required = p.has("required") && p.get("required").getAsBoolean();
        if (required) {
          String name = p.get("name").getAsString();
          if (p.has("default")) {
            params.put(name, p.get("default").getAsString());
          } else {
            params.put(name, "");
          }
        }
      }
    }
    return params;
  }

  private String findNextMissingParam(JsonObject schemaDef, Map<String, Object> existing) {
    if (schemaDef != null && schemaDef.has("params")) {
      for (JsonElement el : schemaDef.getAsJsonArray("params")) {
        String name = el.getAsJsonObject().get("name").getAsString();
        if (!existing.containsKey(name)) {
          return name;
        }
      }
    }
    return "param" + existing.size();
  }

  private Object defaultForSchemaParam(JsonObject schemaDef, String paramName) {
    if (schemaDef != null && schemaDef.has("params")) {
      for (JsonElement el : schemaDef.getAsJsonArray("params")) {
        JsonObject p = el.getAsJsonObject();
        if (paramName.equals(p.get("name").getAsString()) && p.has("default")) {
          return p.get("default").getAsString();
        }
      }
    }
    return "";
  }

  // ── Labeled item helpers ────────────────────────────────

  private record LabeledItem(String value, String label) {}

  private List<LabeledItem> buildPlayerItems() {
    List<LabeledItem> items = new ArrayList<>();
    items.add(new LabeledItem("$currentPlayer", "Current Player"));
    items.add(new LabeledItem("$player.id", "Loop Player (forEach variable)"));
    for (String pid : ctx().playerIds()) {
      items.add(new LabeledItem(pid, pid));
    }
    return items;
  }

  private List<LabeledItem> buildZoneItems() {
    StepEditorContext c = ctx();
    List<LabeledItem> items = new ArrayList<>();
    for (String zid : c.zoneIds()) {
      items.add(new LabeledItem(zid, zid));
      if (c.perPlayerZoneIds().contains(zid)) {
        items.add(new LabeledItem(zid + "_$currentPlayer",
            zid + " (current player)"));
        items.add(new LabeledItem(zid + "_$player.id",
            zid + " (loop player)"));
      }
    }
    return items;
  }

  private List<LabeledItem> buildDeckItems() {
    return ctx().deckIds().stream()
        .map(id -> new LabeledItem(id, id)).toList();
  }

  private List<LabeledItem> buildPoolItems() {
    return ctx().poolIds().stream()
        .map(id -> new LabeledItem(id, id)).toList();
  }

  private List<LabeledItem> buildPhaseItems() {
    return ctx().phaseNames().stream()
        .map(id -> new LabeledItem(id, id)).toList();
  }

  // ── Combo-box builders ────────────────────────────────

  /**
   * Creates an editable ComboBox that shows user-friendly labels in the dropdown but stores
   * underlying expression values (e.g., "$currentPlayer" displays as "Current Player").
   */
  private ComboBox<String> makeLabeledComboBox(
      String currentValue, Supplier<List<LabeledItem>> itemsSupplier, Consumer<Object> onChanged) {
    ComboBox<String> box = new ComboBox<>();
    box.setEditable(true);
    box.getStyleClass().add("step-field");
    box.setMaxWidth(Double.MAX_VALUE);
    HBox.setHgrow(box, Priority.ALWAYS);

    List<LabeledItem> initialItems = itemsSupplier.get();
    Map<String, String> valueToLabel = new LinkedHashMap<>();
    Map<String, String> labelToValue = new LinkedHashMap<>();
    for (LabeledItem li : initialItems) {
      box.getItems().add(li.value());
      valueToLabel.put(li.value(), li.label());
      labelToValue.put(li.label(), li.value());
    }

    StringConverter<String> converter = new StringConverter<>() {
      @Override
      public String toString(String value) {
        return value == null ? "" : valueToLabel.getOrDefault(value, value);
      }

      @Override
      public String fromString(String label) {
        return labelToValue.getOrDefault(label, label);
      }
    };
    box.setConverter(converter);

    box.setCellFactory(_ -> new ListCell<>() {
      @Override
      protected void updateItem(String item, boolean empty) {
        super.updateItem(item, empty);
        setText(empty || item == null ? null : valueToLabel.getOrDefault(item, item));
      }
    });

    box.setValue(currentValue);

    box.setOnShowing(_ -> {
      String prev = box.getValue();
      box.getItems().clear();
      valueToLabel.clear();
      labelToValue.clear();
      for (LabeledItem li : itemsSupplier.get()) {
        box.getItems().add(li.value());
        valueToLabel.put(li.value(), li.label());
        labelToValue.put(li.label(), li.value());
      }
      box.setValue(prev);
    });

    box.valueProperty().addListener((obs, o, v) -> {
      if (v != null) {
        onChanged.accept(v);
      }
    });
    return box;
  }

  private ComboBox<String> makeFixedComboBox(
      String currentValue, List<String> items, Consumer<Object> onChanged) {
    ComboBox<String> box = new ComboBox<>();
    box.getItems().addAll(items);
    box.setValue(currentValue);
    box.getStyleClass().add("step-field");
    box.setMaxWidth(Double.MAX_VALUE);
    HBox.setHgrow(box, Priority.ALWAYS);
    box.valueProperty().addListener((obs, o, v) -> {
      if (v != null) {
        onChanged.accept(v);
      }
    });
    return box;
  }

  /**
   * Creates a number field that also offers a dropdown of variable references, so the user can
   * either type a literal number or pick a game variable without typing $ syntax.
   */
  private Node makeNumberField(String currentValue, Consumer<Object> onChanged) {
    ComboBox<String> box = new ComboBox<>();
    box.setEditable(true);
    box.getStyleClass().add("step-field");
    box.setMaxWidth(Double.MAX_VALUE);
    HBox.setHgrow(box, Priority.ALWAYS);

    Map<String, String> valueToLabel = new LinkedHashMap<>();
    Map<String, String> labelToValue = new LinkedHashMap<>();

    Runnable refreshItems = () -> {
      box.getItems().clear();
      valueToLabel.clear();
      labelToValue.clear();
      for (String param : List.of("currentBet", "balance", "handTotal")) {
        String val = "$" + param;
        String lbl = "Variable: " + param;
        box.getItems().add(val);
        valueToLabel.put(val, lbl);
        labelToValue.put(lbl, val);
      }
    };
    refreshItems.run();

    box.setConverter(new StringConverter<>() {
      @Override
      public String toString(String value) {
        if (value == null) {
          return "";
        }
        return valueToLabel.getOrDefault(value, value);
      }

      @Override
      public String fromString(String label) {
        String mapped = labelToValue.get(label);
        if (mapped != null) {
          return mapped;
        }
        return label;
      }
    });

    box.setCellFactory(_ -> new ListCell<>() {
      @Override
      protected void updateItem(String item, boolean empty) {
        super.updateItem(item, empty);
        setText(empty || item == null ? null : valueToLabel.getOrDefault(item, item));
      }
    });

    box.setOnShowing(_ -> refreshItems.run());

    box.setValue(currentValue);

    box.valueProperty().addListener((obs, o, v) -> {
      if (v != null) {
        onChanged.accept(parseValue(v));
      }
    });

    return box;
  }

  // ── If Block ──────────────────────────────────────────

  private Node buildIfBlock(List<Step> parentList, int index, Step.If ifStep) {
    VBox block = new VBox(4);
    block.getStyleClass().addAll("step-block", "step-if");
    block.setPadding(new Insets(6, 10, 6, 10));

    HBox header = buildBlockHeader("IF", parentList, index);

    String[] conditionHolder = {ifStep.condition()};
    ConditionBuilderPanel condBuilder = makeConditionBuilder();
    condBuilder.load(ifStep.condition(), newCond -> {
      conditionHolder[0] = newCond;
      parentList.set(index, new Step.If(newCond, ifStep.thenSteps(), ifStep.elseSteps()));
      notifyChanged();
    });

    VBox thenBox = buildNestedStepList(ifStep.thenSteps(), updatedThen -> {
      parentList.set(index, new Step.If(conditionHolder[0], updatedThen, ifStep.elseSteps()));
      notifyChanged();
    });

    VBox elseBox = buildNestedStepList(ifStep.elseSteps(), updatedElse -> {
      parentList.set(index, new Step.If(conditionHolder[0], ifStep.thenSteps(), updatedElse));
      notifyChanged();
    });

    TitledPane thenPane = new TitledPane("Then Branch (" + ifStep.thenSteps().size() + " steps)",
        thenBox);
    thenPane.setExpanded(true);
    thenPane.getStyleClass().add("step-branch-pane");

    TitledPane elsePane = new TitledPane(
        "Else Branch (" + ifStep.elseSteps().size() + " steps)", elseBox);
    elsePane.setExpanded(!ifStep.elseSteps().isEmpty());
    elsePane.getStyleClass().add("step-branch-pane");

    block.getChildren().addAll(header, condBuilder, thenPane, elsePane);
    return block;
  }

  // ── ForEach Block ─────────────────────────────────────

  private Node buildForEachBlock(List<Step> parentList, int index, Step.ForEach forEach) {
    VBox block = new VBox(4);
    block.getStyleClass().addAll("step-block", "step-foreach");
    block.setPadding(new Insets(6, 10, 6, 10));

    HBox header = buildBlockHeader("FOR EACH", parentList, index);

    ComboBox<String> targetBox = new ComboBox<>();
    targetBox.setEditable(true);
    targetBox.getStyleClass().add("step-field");
    targetBox.setMaxWidth(Double.MAX_VALUE);
    List<String> targetSuggestions = new ArrayList<>();
    targetSuggestions.add("players");
    targetSuggestions.addAll(ctx().zoneIds());
    targetBox.getItems().addAll(targetSuggestions);
    targetBox.setValue(forEach.target());
    targetBox.setOnShowing(e -> {
      String prev = targetBox.getValue();
      targetBox.getItems().clear();
      targetBox.getItems().add("players");
      targetBox.getItems().addAll(ctx().zoneIds());
      targetBox.setValue(prev);
    });

    TextField varField = new TextField(forEach.variable());
    varField.setPromptText("Variable name");
    varField.getStyleClass().add("step-field");

    String[] whereHolder = {forEach.where()};
    ConditionBuilderPanel whereBuilder = makeConditionBuilder();

    VBox bodyBox = buildNestedStepList(forEach.steps(), updatedBody -> {
      parentList.set(index,
          new Step.ForEach(targetBox.getValue(), varField.getText(), whereHolder[0], updatedBody));
      notifyChanged();
    });

    whereBuilder.load(forEach.where(), newWhere -> {
      String w = (newWhere == null || newWhere.isBlank()) ? null : newWhere;
      whereHolder[0] = w;
      parentList.set(index,
          new Step.ForEach(targetBox.getValue(), varField.getText(), w, forEach.steps()));
      notifyChanged();
    });

    Runnable updateParent = () -> {
      parentList.set(index,
          new Step.ForEach(targetBox.getValue(), varField.getText(),
              whereHolder[0], forEach.steps()));
      notifyChanged();
    };
    targetBox.valueProperty().addListener((obs, old, val) -> updateParent.run());
    varField.textProperty().addListener((obs, old, val) -> updateParent.run());

    HBox targetRow = new HBox(8,
        new Label("Target:"), targetBox,
        new Label("as"), varField);
    targetRow.setAlignment(Pos.CENTER_LEFT);
    HBox.setHgrow(targetBox, Priority.ALWAYS);

    Label whereLabel = new Label("Where (filter):");
    whereLabel.getStyleClass().add("step-branch-label");

    TitledPane bodyPane = new TitledPane("Body (" + forEach.steps().size() + " steps)", bodyBox);
    bodyPane.setExpanded(true);
    bodyPane.getStyleClass().add("step-branch-pane");

    block.getChildren().addAll(header, targetRow, whereLabel, whereBuilder, bodyPane);
    return block;
  }

  // ── While Block ───────────────────────────────────────

  private Node buildWhileBlock(List<Step> parentList, int index, Step.While whileStep) {
    VBox block = new VBox(4);
    block.getStyleClass().addAll("step-block", "step-while");
    block.setPadding(new Insets(6, 10, 6, 10));

    HBox header = buildBlockHeader("WHILE", parentList, index);

    String[] condHolder = {whileStep.condition()};
    ConditionBuilderPanel condBuilder = makeConditionBuilder();

    VBox bodyBox = buildNestedStepList(whileStep.steps(), updatedBody -> {
      parentList.set(index, new Step.While(condHolder[0], updatedBody));
      notifyChanged();
    });

    condBuilder.load(whileStep.condition(), newCond -> {
      condHolder[0] = newCond;
      parentList.set(index, new Step.While(newCond, whileStep.steps()));
      notifyChanged();
    });

    TitledPane bodyPane = new TitledPane("Body (" + whileStep.steps().size() + " steps)", bodyBox);
    bodyPane.setExpanded(true);
    bodyPane.getStyleClass().add("step-branch-pane");

    block.getChildren().addAll(header, condBuilder, bodyPane);
    return block;
  }

  // ── Call Block ────────────────────────────────────────

  private Node buildCallBlock(List<Step> parentList, int index, Step.Call call) {
    VBox block = new VBox(4);
    block.getStyleClass().addAll("step-block", "step-call");
    block.setPadding(new Insets(6, 10, 6, 10));

    HBox header = buildBlockHeader("CALL", parentList, index);

    Supplier<List<LabeledItem>> procItems = () -> ctx().procedureNames().stream()
        .map(n -> new LabeledItem(n, n)).toList();
    ComboBox<String> procBox = makeLabeledComboBox(
        call.procedure(),
        procItems,
        v -> {
          parentList.set(index, new Step.Call((String) v, call.args()));
          notifyChanged();
        });

    HBox row = new HBox(8, new Label("Procedure:"), procBox);
    row.setAlignment(Pos.CENTER_LEFT);
    HBox.setHgrow(procBox, Priority.ALWAYS);

    block.getChildren().addAll(header, row);
    return block;
  }

  // ── Nested step lists ─────────────────────────────────

  private VBox buildNestedStepList(List<Step> steps, Consumer<List<Step>> onChanged) {
    List<Step> mutableSteps = steps instanceof ArrayList ? steps : new ArrayList<>(steps);
    VBox container = new VBox(3);
    container.getStyleClass().add("step-nested");
    container.setPadding(new Insets(4, 0, 4, 12));

    for (int i = 0; i < mutableSteps.size(); i++) {
      container.getChildren().add(buildStepBlock(mutableSteps, i));
    }

    ComboBox<String> typeSelector = new ComboBox<>();
    typeSelector.getItems().addAll("Action", "If", "ForEach", "While", "Call");
    typeSelector.setValue("Action");
    typeSelector.setMaxWidth(100);

    Button addBtn = new Button("+");
    addBtn.getStyleClass().add("step-small-btn");
    addBtn.setOnAction(e -> {
      mutableSteps.add(createDefaultStep(typeSelector.getValue()));
      onChanged.accept(mutableSteps);
      refreshNestedStepList(container, mutableSteps, onChanged, typeSelector);
    });

    HBox addRow = new HBox(4, typeSelector, addBtn);
    addRow.setAlignment(Pos.CENTER_LEFT);
    container.getChildren().add(addRow);

    return container;
  }

  private void refreshNestedStepList(
      VBox container, List<Step> steps, Consumer<List<Step>> onChanged,
      ComboBox<String> typeSelector) {
    container.getChildren().clear();
    for (int i = 0; i < steps.size(); i++) {
      container.getChildren().add(buildStepBlock(steps, i));
    }
    Button addBtn = new Button("+");
    addBtn.getStyleClass().add("step-small-btn");
    addBtn.setOnAction(e -> {
      steps.add(createDefaultStep(typeSelector.getValue()));
      onChanged.accept(steps);
      refreshNestedStepList(container, steps, onChanged, typeSelector);
    });
    HBox addRow = new HBox(4, typeSelector, addBtn);
    addRow.setAlignment(Pos.CENTER_LEFT);
    container.getChildren().add(addRow);
  }

  // ── Block header (move/delete controls) ───────────────

  private HBox buildBlockHeader(String title, List<Step> parentList, int index) {
    Label titleLabel = new Label(title);
    titleLabel.getStyleClass().add("step-block-title");

    Button upBtn = new Button("\u25B2");
    upBtn.getStyleClass().add("step-small-btn");
    upBtn.setDisable(index == 0);
    upBtn.setOnAction(e -> {
      if (index > 0) {
        Step s = parentList.remove(index);
        parentList.add(index - 1, s);
        notifyChanged();
        refreshView();
      }
    });

    Button downBtn = new Button("\u25BC");
    downBtn.getStyleClass().add("step-small-btn");
    downBtn.setDisable(index >= parentList.size() - 1);
    downBtn.setOnAction(e -> {
      if (index < parentList.size() - 1) {
        Step s = parentList.remove(index);
        parentList.add(index + 1, s);
        notifyChanged();
        refreshView();
      }
    });

    Button deleteBtn = new Button("\u2715");
    deleteBtn.getStyleClass().addAll("step-small-btn", "step-delete-btn");
    deleteBtn.setOnAction(e -> {
      parentList.remove(index);
      notifyChanged();
      refreshView();
    });

    HBox header = new HBox(6, titleLabel, upBtn, downBtn, deleteBtn);
    header.setAlignment(Pos.CENTER_LEFT);
    HBox.setHgrow(titleLabel, Priority.ALWAYS);
    return header;
  }

  // ── Condition builder factory ────────────────────────

  private ConditionBuilderPanel makeConditionBuilder() {
    ConditionBuilderPanel panel = new ConditionBuilderPanel();
    panel.setContextSupplier(contextSupplier);
    return panel;
  }

  // ── Defaults ──────────────────────────────────────────

  private Step createDefaultStep(String type) {
    return switch (type) {
      case "If" -> new Step.If("true", new ArrayList<>(), new ArrayList<>());
      case "ForEach" -> new Step.ForEach("players", "player", null, new ArrayList<>());
      case "While" -> new Step.While("false", new ArrayList<>());
      case "Call" -> new Step.Call("procedureName", Map.of());
      default -> new Step.Action("setVar",
          new LinkedHashMap<>(Map.of("variable", "myVar", "value", "")));
    };
  }

  private Object parseValue(String text) {
    if ("true".equals(text)) {
      return true;
    }
    if ("false".equals(text)) {
      return false;
    }
    try {
      return Integer.parseInt(text);
    } catch (NumberFormatException e) {
      try {
        return Double.parseDouble(text);
      } catch (NumberFormatException e2) {
        return text;
      }
    }
  }

  private void notifyChanged() {
    if (onStepsChanged != null) {
      onStepsChanged.accept(currentSteps);
    }
  }
}
