package oogasalad.view.authoring;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Block-based condition builder that replaces raw expression text fields. Conditions are composed
 * of one or more rows of {@code [left] [operator] [right]}, joined by AND / OR connectors.
 * A "Raw" toggle lets advanced users fall back to free-text editing.
 */
public class ConditionBuilderPanel extends VBox {

  private static final Pattern COMPARISON =
      Pattern.compile("^\\s*(.+?)\\s*(==|!=|>=|<=|>|<)\\s*(.+?)\\s*$");

  private static final List<String> OPERATORS = List.of("==", "!=", "<", ">", "<=", ">=");
  private static final List<String> CONNECTORS = List.of("AND (&&)", "OR (||)");

  private final VBox rowsBox = new VBox(4);
  private final TextField rawField = new TextField();
  private final ToggleButton rawToggle = new ToggleButton("Raw");
  private final List<ConditionRow> rows = new ArrayList<>();
  private Consumer<String> onChange;
  private Supplier<StepEditorContext> contextSupplier = StepEditorContext::empty;
  private boolean suppressEvents;

  public ConditionBuilderPanel() {
    setSpacing(4);
    getStyleClass().add("condition-builder");

    rawField.getStyleClass().addAll("step-field", "step-expression-field");
    rawField.setPromptText("Raw expression");
    rawField.textProperty().addListener((obs, o, v) -> {
      if (!suppressEvents) {
        fireChange();
      }
    });

    rawToggle.getStyleClass().add("step-small-btn");
    rawToggle.setOnAction(e -> toggleMode());

    rebuild();
  }

  public void setContextSupplier(Supplier<StepEditorContext> supplier) {
    this.contextSupplier = supplier;
  }

  public void load(String expression, Consumer<String> changeHandler) {
    this.onChange = changeHandler;
    suppressEvents = true;
    rows.clear();
    if (expression == null || expression.isBlank()) {
      rows.add(new ConditionRow(null, "", "==", ""));
    } else {
      parseIntoRows(expression);
    }
    rawField.setText(expression != null ? expression : "");
    suppressEvents = false;
    rebuild();
  }

  public String build() {
    if (rawToggle.isSelected()) {
      return rawField.getText();
    }
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < rows.size(); i++) {
      ConditionRow r = rows.get(i);
      if (i > 0 && r.connector != null) {
        sb.append(r.connector.contains("||") ? " || " : " && ");
      }
      String left = r.left.trim();
      String op = r.operator;
      String right = formatRightSide(r.right.trim());
      sb.append(left).append(' ').append(op).append(' ').append(right);
    }
    return sb.toString();
  }

  // ── Parsing ───────────────────────────────────────────

  private void parseIntoRows(String expr) {
    String[] parts = expr.split("\\s*(&&|\\|\\|)\\s*");
    List<String> connectors = new ArrayList<>();
    Matcher connMatcher = Pattern.compile("(&&|\\|\\|)").matcher(expr);
    while (connMatcher.find()) {
      connectors.add(connMatcher.group(1).equals("||") ? "OR (||)" : "AND (&&)");
    }

    for (int i = 0; i < parts.length; i++) {
      String part = parts[i].trim();
      String conn = i > 0 && i - 1 < connectors.size() ? connectors.get(i - 1) : null;

      Matcher m = COMPARISON.matcher(part);
      if (m.matches()) {
        String left = m.group(1).trim();
        String op = m.group(2).trim();
        String right = unformatRightSide(m.group(3).trim());
        rows.add(new ConditionRow(conn, left, op, right));
      } else {
        rows.add(new ConditionRow(conn, part, "==", "true"));
      }
    }

    if (rows.isEmpty()) {
      rows.add(new ConditionRow(null, "", "==", ""));
    }
  }

  /**
   * Strip surrounding quotes from a parsed right-side value so the dropdown shows the plain
   * string.
   */
  private String unformatRightSide(String raw) {
    if (raw.length() >= 2 && raw.startsWith("'") && raw.endsWith("'")) {
      return raw.substring(1, raw.length() - 1);
    }
    return raw;
  }

  /**
   * Add single quotes around a right-side value if it looks like a non-numeric, non-boolean,
   * non-variable string literal.
   */
  private String formatRightSide(String value) {
    if (value.isEmpty()) {
      return "''";
    }
    if ("true".equals(value) || "false".equals(value)) {
      return value;
    }
    if (value.startsWith("$") || value.startsWith("'")) {
      return value;
    }
    try {
      Double.parseDouble(value);
      return value;
    } catch (NumberFormatException ignored) {
      // Non-numeric string — quote it
    }
    return "'" + value + "'";
  }

  // ── UI Building ───────────────────────────────────────

  private void rebuild() {
    getChildren().clear();

    if (rawToggle.isSelected()) {
      HBox rawRow = new HBox(6, rawField, rawToggle);
      rawRow.setAlignment(Pos.CENTER_LEFT);
      HBox.setHgrow(rawField, Priority.ALWAYS);
      getChildren().add(rawRow);
      return;
    }

    for (int i = 0; i < rows.size(); i++) {
      rowsBox.getChildren().add(buildRowUI(i));
    }

    Button addBtn = new Button("+ Add Condition");
    addBtn.getStyleClass().add("step-small-btn");
    addBtn.setOnAction(e -> {
      rows.add(new ConditionRow("AND (&&)", "", "==", ""));
      rebuild();
      fireChange();
    });

    HBox footer = new HBox(8, addBtn, rawToggle);
    footer.setAlignment(Pos.CENTER_LEFT);

    getChildren().addAll(rowsBox, footer);
    rowsBox.getChildren().clear();
    for (int i = 0; i < rows.size(); i++) {
      rowsBox.getChildren().add(buildRowUI(i));
    }
  }

  private HBox buildRowUI(int idx) {
    ConditionRow row = rows.get(idx);
    HBox hbox = new HBox(4);
    hbox.setAlignment(Pos.CENTER_LEFT);
    hbox.setPadding(new Insets(2, 0, 2, 0));

    if (idx > 0) {
      ComboBox<String> connBox = new ComboBox<>();
      connBox.getItems().addAll(CONNECTORS);
      connBox.setValue(row.connector != null ? row.connector : "AND (&&)");
      connBox.setPrefWidth(90);
      connBox.getStyleClass().add("step-field");
      connBox.valueProperty().addListener((obs, o, v) -> {
        row.connector = v;
        fireChange();
      });
      hbox.getChildren().add(connBox);
    }

    ComboBox<String> leftBox = buildLeftComboBox(row.left);
    leftBox.valueProperty().addListener((obs, o, v) -> {
      if (v != null) {
        row.left = v;
        fireChange();
      }
    });

    ComboBox<String> opBox = new ComboBox<>();
    opBox.getItems().addAll(OPERATORS);
    opBox.setValue(row.operator);
    opBox.setPrefWidth(70);
    opBox.getStyleClass().add("step-field");
    opBox.valueProperty().addListener((obs, o, v) -> {
      row.operator = v;
      fireChange();
    });

    ComboBox<String> rightBox = buildRightComboBox(row.right);
    rightBox.valueProperty().addListener((obs, o, v) -> {
      if (v != null) {
        row.right = v;
        fireChange();
      }
    });

    Button removeBtn = new Button("\u2715");
    removeBtn.getStyleClass().addAll("step-small-btn", "step-delete-btn");
    removeBtn.setOnAction(e -> {
      if (rows.size() > 1) {
        rows.remove(idx);
        if (!rows.isEmpty() && rows.getFirst().connector != null) {
          rows.getFirst().connector = null;
        }
        rebuild();
        fireChange();
      }
    });
    removeBtn.setDisable(rows.size() <= 1);

    HBox.setHgrow(leftBox, Priority.ALWAYS);
    HBox.setHgrow(rightBox, Priority.ALWAYS);
    hbox.getChildren().addAll(leftBox, opBox, rightBox, removeBtn);
    return hbox;
  }

  private ComboBox<String> buildLeftComboBox(String currentValue) {
    ComboBox<String> box = new ComboBox<>();
    box.setEditable(true);
    box.getStyleClass().add("step-field");
    box.setMaxWidth(Double.MAX_VALUE);

    populateLeftSuggestions(box);
    box.setValue(currentValue);

    box.setOnShowing(_ -> {
      String prev = box.getValue();
      populateLeftSuggestions(box);
      box.setValue(prev);
    });

    return box;
  }

  private void populateLeftSuggestions(ComboBox<String> box) {
    box.getItems().clear();
    StepEditorContext c = contextSupplier.get();

    box.getItems().add("player.active");
    box.getItems().add("player.type");
    box.getItems().add("player.role");
    box.getItems().add("player.currentBet");
    box.getItems().add("player.balance");
    box.getItems().add("$player.id");

    box.getItems().add("gameOver");
    box.getItems().add("playerDone");
    box.getItems().add("response");

    for (String zone : c.zoneIds()) {
      box.getItems().add("handTotal('" + zone + "')");
      box.getItems().add("count('" + zone + "')");
    }
    for (String zone : c.perPlayerZoneIds()) {
      box.getItems().add("handTotal('" + zone + "_$player.id')");
      box.getItems().add("count('" + zone + "_$player.id')");
    }

    box.getItems().add("activePlayers()");
    box.getItems().add("playerCount()");
  }

  private ComboBox<String> buildRightComboBox(String currentValue) {
    ComboBox<String> box = new ComboBox<>();
    box.setEditable(true);
    box.getStyleClass().add("step-field");
    box.setMaxWidth(Double.MAX_VALUE);

    populateRightSuggestions(box);
    box.setValue(currentValue);

    box.setOnShowing(_ -> {
      String prev = box.getValue();
      populateRightSuggestions(box);
      box.setValue(prev);
    });

    return box;
  }

  private void populateRightSuggestions(ComboBox<String> box) {
    box.getItems().clear();

    box.getItems().add("true");
    box.getItems().add("false");

    box.getItems().add("human");
    box.getItems().add("ai");
    box.getItems().add("Player");
    box.getItems().add("Dealer");

    box.getItems().add("fold");
    box.getItems().add("call");
    box.getItems().add("raise");
    box.getItems().add("check");
    box.getItems().add("hit");
    box.getItems().add("stand");

    box.getItems().add("0");
    box.getItems().add("1");
    box.getItems().add("21");

    StepEditorContext c = contextSupplier.get();
    for (String pid : c.playerIds()) {
      box.getItems().add(pid);
    }
  }

  private void toggleMode() {
    if (rawToggle.isSelected()) {
      rawField.setText(build());
    } else {
      String expr = rawField.getText();
      rows.clear();
      if (expr == null || expr.isBlank()) {
        rows.add(new ConditionRow(null, "", "==", ""));
      } else {
        suppressEvents = true;
        parseIntoRows(expr);
        suppressEvents = false;
      }
    }
    rebuild();
  }

  private void fireChange() {
    if (!suppressEvents && onChange != null) {
      onChange.accept(build());
    }
  }

  private static class ConditionRow {

    String connector;
    String left;
    String operator;
    String right;

    ConditionRow(String connector, String left, String operator, String right) {
      this.connector = connector;
      this.left = left;
      this.operator = operator;
      this.right = right;
    }
  }
}
