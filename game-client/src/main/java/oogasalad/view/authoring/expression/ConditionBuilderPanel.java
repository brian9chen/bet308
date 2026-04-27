package oogasalad.view.authoring.expression;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import oogasalad.view.authoring.step.StepEditorContext;

/**
 * Visual condition builder: each row is {@code Subject} (catalog) + optional slot controls +
 * {@code Operator} (friendly labels) + {@code Value} (typed by subject). Rows join with AND/OR.
 * A "Raw" toggle edits the expression string directly when structured parsing is not possible.
 *
 * @author Michael Lei
 */
public class ConditionBuilderPanel extends VBox {

  private final ConditionSubjectCatalog catalog;
  private final ConditionExpressionMapper mapper;
  private final ResourceBundle uiText;
  private final String connectorAndLabel;
  private final String connectorOrLabel;

  private final VBox rowsBox = new VBox(6);
  private final TextField rawField = new TextField();
  private final ToggleButton rawToggle = new ToggleButton();
  private final List<StructuredRow> structuredRows = new ArrayList<>();
  private Consumer<String> onChange;
  private Supplier<StepEditorContext> contextSupplier = StepEditorContext::empty;
  private boolean suppressEvents;

  public ConditionBuilderPanel() {
    this(ResourceBundle.getBundle("i18n.English"));
  }

  public ConditionBuilderPanel(ResourceBundle uiText) {
    this.catalog = ConditionSubjectCatalog.loadDefault();
    this.mapper = new ConditionExpressionMapper(catalog);
    this.uiText = uiText;
    this.connectorAndLabel = t("authoring.condition.connector.and");
    this.connectorOrLabel = t("authoring.condition.connector.or");

    setSpacing(4);
    getStyleClass().add("condition-builder");

    rawField.getStyleClass().addAll("step-field", "step-expression-field");
    rawField.setPromptText(t("authoring.condition.rawExpressionPrompt"));
    rawField.textProperty().addListener((obs, o, v) -> {
      if (!suppressEvents) {
        fireChange();
      }
    });

    rawToggle.getStyleClass().add("step-small-btn");
    rawToggle.setText(t("authoring.condition.rawToggle"));
    rawToggle.setOnAction(e -> toggleMode());

    rebuild();
  }

  public void setContextSupplier(Supplier<StepEditorContext> supplier) {
    this.contextSupplier = supplier != null ? supplier : StepEditorContext::empty;
  }

  public void load(String expression, Consumer<String> changeHandler) {
    this.onChange = changeHandler;
    suppressEvents = true;
    structuredRows.clear();
    String expr = expression != null ? expression : "";
    rawField.setText(expr);

    if (expr.isBlank()) {
      rawToggle.setSelected(false);
      structuredRows.add(StructuredRow.defaultRow(catalog));
    } else {
      Optional<List<ConditionExpressionMapper.ConditionRowModel>> parsed = mapper.parseStructured(expr);
      if (parsed.isPresent()) {
        rawToggle.setSelected(false);
        for (ConditionExpressionMapper.ConditionRowModel m : parsed.get()) {
          structuredRows.add(StructuredRow.fromModel(m, catalog));
        }
      } else {
        rawToggle.setSelected(true);
        structuredRows.add(StructuredRow.defaultRow(catalog));
      }
    }
    suppressEvents = false;
    if (!rawToggle.isSelected()) {
      structuredRows.forEach(this::ensureSlotDefaults);
    }
    rebuild();
  }

  public String build() {
    if (rawToggle.isSelected()) {
      return rawField.getText();
    }
    return mapper.emit(toModels());
  }

  private List<ConditionExpressionMapper.ConditionRowModel> toModels() {
    List<ConditionExpressionMapper.ConditionRowModel> list = new ArrayList<>();
    for (StructuredRow r : structuredRows) {
      list.add(new ConditionExpressionMapper.ConditionRowModel(
          r.connector,
          r.subjectId,
          Map.copyOf(r.slotValues),
          null,
          r.operatorToken,
          r.rightRaw));
    }
    return list;
  }

  private void rebuild() {
    getChildren().clear();

    if (rawToggle.isSelected()) {
      HBox rawRow = new HBox(6, rawField, rawToggle);
      rawRow.setAlignment(Pos.CENTER_LEFT);
      HBox.setHgrow(rawField, Priority.ALWAYS);
      getChildren().add(rawRow);
      return;
    }

    rowsBox.getChildren().clear();
    for (int i = 0; i < structuredRows.size(); i++) {
      rowsBox.getChildren().add(buildStructuredRowUI(i));
    }

    Button addBtn = new Button(t("authoring.condition.addCondition"));
    addBtn.getStyleClass().add("step-small-btn");
    addBtn.setOnAction(e -> {
      structuredRows.add(StructuredRow.newRowWithConnector(catalog, connectorAndLabel));
      rebuild();
      fireChange();
    });

    HBox footer = new HBox(8, addBtn, rawToggle);
    footer.setAlignment(Pos.CENTER_LEFT);

    getChildren().addAll(rowsBox, footer);
  }

  private VBox buildStructuredRowUI(int idx) {
    StructuredRow row = structuredRows.get(idx);
    VBox rowBox = new VBox(4);
    rowBox.setPadding(new Insets(2, 0, 2, 0));

    HBox top = new HBox(6);
    top.setAlignment(Pos.CENTER_LEFT);

    if (idx > 0) {
      ComboBox<String> connBox = new ComboBox<>();
      connBox.getItems().addAll(List.of(connectorAndLabel, connectorOrLabel));
      connBox.setValue(row.connector != null ? row.connector : connectorAndLabel);
      connBox.setPrefWidth(100);
      connBox.getStyleClass().add("step-field");
      connBox.valueProperty().addListener((obs, o, v) -> {
        row.connector = v;
        fireChange();
      });
      top.getChildren().add(connBox);
    }

    Label subjLabel = new Label(t("authoring.condition.subjectLabel"));
    subjLabel.getStyleClass().add("step-param-key");
    subjLabel.setMinWidth(52);

    ComboBox<String> subjectBox = new ComboBox<>();
    subjectBox.getStyleClass().add("step-field");
    for (ConditionSubjectCatalog.ConditionSubject s : catalog.subjects()) {
      subjectBox.getItems().add(s.id());
    }
    subjectBox.setValue(row.subjectId);
    subjectBox.setPrefWidth(200);
    subjectBox.setCellFactory(lv -> new ListCell<>() {
      @Override
      protected void updateItem(String id, boolean empty) {
        super.updateItem(id, empty);
        if (empty || id == null) {
          setText(null);
        } else {
          setText(catalog.subjectById(id).map(ConditionSubjectCatalog.ConditionSubject::label).orElse(id));
        }
      }
    });
    subjectBox.setButtonCell(new ListCell<>() {
      @Override
      protected void updateItem(String id, boolean empty) {
        super.updateItem(id, empty);
        if (empty || id == null) {
          setText(null);
        } else {
          setText(catalog.subjectById(id).map(ConditionSubjectCatalog.ConditionSubject::label).orElse(id));
        }
      }
    });
    subjectBox.valueProperty().addListener((obs, o, v) -> {
      if (v != null) {
        row.subjectId = v;
        row.slotValues.clear();
        ensureSlotDefaults(row);
        fireChange();
        rebuild();
      }
    });

    top.getChildren().addAll(subjLabel, subjectBox);

    catalog.subjectById(row.subjectId).ifPresent(sub -> {
      for (ConditionSubjectCatalog.ConditionSlot slot : sub.slots()) {
        Label slotLab = new Label(slot.name() + ":");
        slotLab.getStyleClass().add("step-param-key");
        slotLab.setMinWidth(40);
        ComboBox<String> slotBox = buildSlotCombo(slot, row);
        slotBox.setPrefWidth(130);
        top.getChildren().addAll(slotLab, slotBox);
      }
    });

    HBox bottom = new HBox(6);
    bottom.setAlignment(Pos.CENTER_LEFT);
    Label opLab = new Label(t("authoring.condition.opLabel"));
    opLab.getStyleClass().add("step-param-key");
    opLab.setMinWidth(52);

    ComboBox<String> opBox = new ComboBox<>();
    opBox.getStyleClass().add("step-field");
    for (ConditionSubjectCatalog.ConditionOperator op : catalog.operators()) {
      opBox.getItems().add(op.token());
    }
    opBox.setValue(row.operatorToken);
    opBox.setPrefWidth(200);
    opBox.setCellFactory(lv -> new ListCell<>() {
      @Override
      protected void updateItem(String token, boolean empty) {
        super.updateItem(token, empty);
        if (empty || token == null) {
          setText(null);
        } else {
          setText(catalog.operatorByToken(token).map(ConditionSubjectCatalog.ConditionOperator::label).orElse(token));
        }
      }
    });
    opBox.setButtonCell(new ListCell<>() {
      @Override
      protected void updateItem(String token, boolean empty) {
        super.updateItem(token, empty);
        if (empty || token == null) {
          setText(null);
        } else {
          setText(catalog.operatorByToken(token).map(ConditionSubjectCatalog.ConditionOperator::label).orElse(token));
        }
      }
    });
    opBox.valueProperty().addListener((obs, o, v) -> {
      if (v != null) {
        row.operatorToken = v;
        fireChange();
      }
    });

    Label valLab = new Label(t("authoring.condition.valueLabel"));
    valLab.getStyleClass().add("step-param-key");
    valLab.setMinWidth(44);

    javafx.scene.Node valueNode = buildValueControl(row);
    HBox.setHgrow(valueNode, Priority.ALWAYS);

    Button removeBtn = new Button("\u2715");
    removeBtn.getStyleClass().addAll("step-small-btn", "step-delete-btn");
    removeBtn.setOnAction(e -> {
      if (structuredRows.size() > 1) {
        structuredRows.remove(idx);
        if (!structuredRows.isEmpty() && structuredRows.getFirst().connector != null) {
          structuredRows.getFirst().connector = null;
        }
        rebuild();
        fireChange();
      }
    });
    removeBtn.setDisable(structuredRows.size() <= 1);

    bottom.getChildren().addAll(opLab, opBox, valLab, valueNode, removeBtn);
    rowBox.getChildren().addAll(top, bottom);
    return rowBox;
  }

  private ComboBox<String> buildSlotCombo(ConditionSubjectCatalog.ConditionSlot slot, StructuredRow row) {
    ComboBox<String> box = new ComboBox<>();
    box.getStyleClass().add("step-field");
    Runnable refresh = () -> {
      String prev = box.getValue();
      box.getItems().clear();
      StepEditorContext c = contextSupplier.get();
      switch (slot.kind()) {
        case "zone" -> {
          box.getItems().addAll(c.zoneIds());
          for (String z : c.perPlayerZoneIds()) {
            box.getItems().add(z + "_$player.id");
          }
        }
        case "pool" -> box.getItems().addAll(c.poolIds());
        case "enum" -> box.getItems().addAll(slot.values());
        default -> {
        }
      }
      if (prev != null && box.getItems().contains(prev)) {
        box.setValue(prev);
      } else if (!box.getItems().isEmpty()) {
        box.setValue(box.getItems().getFirst());
        row.slotValues.put(slot.name(), box.getValue());
      } else {
        row.slotValues.put(slot.name(), "");
        box.setValue(null);
      }
    };
    refresh.run();
    box.setOnShowing(_ -> refresh.run());
    String current = row.slotValues.getOrDefault(slot.name(), "");
    if (!current.isEmpty() && box.getItems().contains(current)) {
      box.setValue(current);
    } else if (!box.getItems().isEmpty()) {
      box.setValue(box.getItems().getFirst());
      row.slotValues.put(slot.name(), box.getValue());
    }
    box.valueProperty().addListener((obs, o, v) -> {
      row.slotValues.put(slot.name(), v != null ? v : "");
      fireChange();
    });
    return box;
  }

  private javafx.scene.Node buildValueControl(StructuredRow row) {
    Optional<ConditionSubjectCatalog.ConditionSubject> sub = catalog.subjectById(row.subjectId);
    String kind = sub.map(ConditionSubjectCatalog.ConditionSubject::valueKind).orElse("number");

    return switch (kind) {
      case "gameParam" -> {
        ComboBox<String> box = new ComboBox<>();
        box.setEditable(true);
        box.getStyleClass().add("step-field");
        box.setMaxWidth(Double.MAX_VALUE);
        Runnable refresh = () -> {
          String prev = displayParamName(row.rightRaw);
          box.getItems().clear();
          box.getItems().addAll(contextSupplier.get().paramNames());
          addCommonRightSuggestions(box);
          if (prev != null && !prev.isEmpty()) {
            if (!box.getItems().contains(prev)) {
              box.getItems().addFirst(prev);
            }
            box.setValue(prev);
          }
        };
        refresh.run();
        box.setOnShowing(_ -> refresh.run());
        String disp = displayParamName(row.rightRaw);
        if (!disp.isEmpty()) {
          box.setValue(disp);
        }
        box.valueProperty().addListener((obs, o, v) -> {
          row.rightRaw = paramExprFromDisplay(v != null ? v : "");
          fireChange();
        });
        yield box;
      }
      case "variable" -> {
        ComboBox<String> box = new ComboBox<>();
        box.setEditable(true);
        box.getStyleClass().add("step-field");
        box.setMaxWidth(Double.MAX_VALUE);
        populateVariableSuggestions(box);
        box.setValue(row.rightRaw);
        box.setOnShowing(_ -> {
          String prev = box.getValue();
          populateVariableSuggestions(box);
          box.setValue(prev);
        });
        box.valueProperty().addListener((obs, o, v) -> {
          if (v != null) {
            row.rightRaw = v;
            fireChange();
          }
        });
        yield box;
      }
      case "string" -> {
        TextField tf = new TextField(row.rightRaw);
        tf.getStyleClass().add("step-field");
        HBox.setHgrow(tf, Priority.ALWAYS);
        tf.textProperty().addListener((obs, o, v) -> {
          row.rightRaw = v != null ? v : "";
          fireChange();
        });
        yield tf;
      }
      default -> {
        TextField tf = new TextField(row.rightRaw);
        tf.getStyleClass().add("step-field");
        tf.setPromptText(t("authoring.condition.numberPrompt"));
        HBox.setHgrow(tf, Priority.ALWAYS);
        tf.textProperty().addListener((obs, o, v) -> {
          row.rightRaw = v != null ? v : "";
          fireChange();
        });
        yield tf;
      }
    };
  }

  private static String displayParamName(String rightRaw) {
    if (rightRaw == null) {
      return "";
    }
    if (rightRaw.startsWith("$params.")) {
      return rightRaw.substring("$params.".length());
    }
    return rightRaw;
  }

  private static String paramExprFromDisplay(String display) {
    if (display == null || display.isBlank()) {
      return "";
    }
    if (display.startsWith("$")) {
      return display;
    }
    try {
      Double.parseDouble(display);
      return display;
    } catch (NumberFormatException ignored) {
      // not a bare number
    }
    return "$params." + display;
  }

  private void populateVariableSuggestions(ComboBox<String> box) {
    box.getItems().clear();
    box.getItems().addAll(
        t("authoring.condition.suggestion.true"),
        t("authoring.condition.suggestion.false"),
        t("authoring.condition.suggestion.human"),
        t("authoring.condition.suggestion.ai"),
        t("authoring.condition.suggestion.player"),
        t("authoring.condition.suggestion.dealer"),
        t("authoring.condition.suggestion.gameOver"),
        t("authoring.condition.suggestion.playerDone"),
        t("authoring.condition.suggestion.response"),
        t("authoring.condition.suggestion.zero"),
        t("authoring.condition.suggestion.one"),
        t("authoring.condition.suggestion.twentyOne"));
    for (String pid : contextSupplier.get().playerIds()) {
      box.getItems().add(pid);
    }
  }

  private void addCommonRightSuggestions(ComboBox<String> box) {
    for (String x : List.of(
        t("authoring.condition.suggestion.true"),
        t("authoring.condition.suggestion.false"),
        t("authoring.condition.suggestion.zero"),
        t("authoring.condition.suggestion.one"),
        t("authoring.condition.suggestion.twentyOne"))) {
      if (!box.getItems().contains(x)) {
        box.getItems().add(x);
      }
    }
  }

  private void toggleMode() {
    if (rawToggle.isSelected()) {
      suppressEvents = true;
      rawField.setText(mapper.emit(toModels()));
      suppressEvents = false;
    } else {
      String expr = rawField.getText();
      if (expr != null && !expr.isBlank()) {
        Optional<List<ConditionExpressionMapper.ConditionRowModel>> p = mapper.parseStructured(expr);
        if (p.isEmpty()) {
          rawToggle.setSelected(true);
          rebuild();
          return;
        }
        structuredRows.clear();
        for (ConditionExpressionMapper.ConditionRowModel m : p.get()) {
          structuredRows.add(StructuredRow.fromModel(m, catalog));
        }
      } else {
        structuredRows.clear();
        structuredRows.add(StructuredRow.defaultRow(catalog));
      }
    }
    rebuild();
  }

  private void ensureSlotDefaults(StructuredRow row) {
    catalog.subjectById(row.subjectId).ifPresent(sub -> {
      StepEditorContext c = contextSupplier.get();
      for (ConditionSubjectCatalog.ConditionSlot slot : sub.slots()) {
        if (row.slotValues.containsKey(slot.name()) && !row.slotValues.get(slot.name()).isEmpty()) {
          continue;
        }
        switch (slot.kind()) {
          case "zone" -> {
            if (!c.zoneIds().isEmpty()) {
              row.slotValues.put(slot.name(), c.zoneIds().getFirst());
            } else if (!c.perPlayerZoneIds().isEmpty()) {
              row.slotValues.put(slot.name(), c.perPlayerZoneIds().getFirst() + "_$player.id");
            } else {
              row.slotValues.put(slot.name(), "");
            }
          }
          case "pool" -> row.slotValues.put(slot.name(),
              c.poolIds().isEmpty() ? "" : c.poolIds().getFirst());
          case "enum" -> row.slotValues.put(slot.name(),
              slot.values().isEmpty() ? "" : slot.values().getFirst());
          default -> row.slotValues.put(slot.name(), "");
        }
      }
    });
  }

  private void fireChange() {
    if (!suppressEvents && onChange != null) {
      onChange.accept(build());
    }
  }

  private static final class StructuredRow {

    String connector;
    String subjectId;
    final Map<String, String> slotValues = new LinkedHashMap<>();
    String operatorToken;
    String rightRaw;

    static StructuredRow defaultRow(ConditionSubjectCatalog catalog) {
      StructuredRow r = new StructuredRow();
      r.connector = null;
      r.subjectId = catalog.subjects().isEmpty() ? "" : catalog.subjects().getFirst().id();
      r.operatorToken = "==";
      r.rightRaw = "";
      return r;
    }

    static StructuredRow newRowWithConnector(
        ConditionSubjectCatalog catalog, String connectorAndLabel) {
      StructuredRow r = defaultRow(catalog);
      r.connector = connectorAndLabel;
      return r;
    }

    static StructuredRow fromModel(ConditionExpressionMapper.ConditionRowModel m,
        ConditionSubjectCatalog catalog) {
      StructuredRow r = new StructuredRow();
      r.connector = m.connector();
      r.subjectId = m.subjectId() != null ? m.subjectId() : "";
      r.slotValues.putAll(m.slotValues());
      r.operatorToken = m.operatorToken() != null ? m.operatorToken() : "==";
      r.rightRaw = m.rightRaw() != null ? m.rightRaw() : "";
      if (r.subjectId.isEmpty() && !catalog.subjects().isEmpty()) {
        r.subjectId = catalog.subjects().getFirst().id();
      }
      if (catalog.operatorByToken(r.operatorToken).isEmpty()) {
        r.operatorToken = "==";
      }
      return r;
    }
  }

  private String t(String key) {
    return uiText.getString(key);
  }
}
