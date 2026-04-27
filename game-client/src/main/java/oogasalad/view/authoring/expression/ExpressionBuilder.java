package oogasalad.view.authoring.expression;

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
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Expression builder with autocomplete support for game expression syntax. Loads the function
 * catalog from resources and provides contextual suggestions as the user types.
 *
 * @author Michael Lei
 */
public class ExpressionBuilder extends VBox {

  private final TextField expressionField;
  private final Label previewLabel;
  private final FlowPane quickInsertPane;
  private final ContextMenu autocompleteMenu = new ContextMenu();
  private final Map<String, FunctionInfo> functions = new LinkedHashMap<>();
  private final List<OperatorInfo> operators = new ArrayList<>();

  public ExpressionBuilder() {
    loadFunctionCatalog();

    getStyleClass().add("expression-builder");
    setSpacing(8);
    setPadding(new Insets(8));

    Label heading = new Label("Expression Builder");
    heading.getStyleClass().add("authoring-heading");

    expressionField = new TextField();
    expressionField.setPromptText("Type an expression... (Ctrl+Space for suggestions)");
    expressionField.getStyleClass().add("expression-input");
    HBox.setHgrow(expressionField, Priority.ALWAYS);

    expressionField.textProperty().addListener((obs, old, text) -> {
      updatePreview(text);
      showAutocomplete(text);
    });

    expressionField.setOnKeyPressed(event -> {
      if (event.isControlDown() && event.getCode().getName().equals("Space")) {
        showAutocomplete(expressionField.getText());
        event.consume();
      }
    });

    previewLabel = new Label("");
    previewLabel.getStyleClass().add("expression-preview");
    previewLabel.setWrapText(true);

    quickInsertPane = buildQuickInsertButtons();

    Label functionsLabel = new Label("Available Functions:");
    functionsLabel.getStyleClass().add("authoring-label");

    VBox functionList = buildFunctionReference();

    getChildren().addAll(heading, expressionField, previewLabel, quickInsertPane,
        functionsLabel, functionList);
  }

  /**
   * Gets the current expression text.
   */
  public String getExpression() {
    return expressionField.getText();
  }

  /**
   * Sets the expression text.
   */
  public void setExpression(String expression) {
    expressionField.setText(expression != null ? expression : "");
  }

  /**
   * Returns the expression text field for binding.
   */
  public TextField expressionField() {
    return expressionField;
  }

  private void updatePreview(String text) {
    if (text == null || text.isBlank()) {
      previewLabel.setText("");
      return;
    }
    StringBuilder preview = new StringBuilder("Expression: ");
    preview.append(text);

    for (Map.Entry<String, FunctionInfo> entry : functions.entrySet()) {
      if (text.contains(entry.getKey() + "(")) {
        preview.append("\n  -> ").append(entry.getKey()).append(": ")
            .append(entry.getValue().description);
        preview.append(" [returns ").append(entry.getValue().returnType).append("]");
      }
    }
    previewLabel.setText(preview.toString());
  }

  private void showAutocomplete(String text) {
    autocompleteMenu.hide();
    if (text == null || text.isBlank()) {
      return;
    }

    int caretPos = expressionField.getCaretPosition();
    String prefix = extractCurrentWord(text, caretPos);
    if (prefix.isEmpty()) {
      return;
    }

    List<MenuItem> items = new ArrayList<>();
    String lowerPrefix = prefix.toLowerCase();

    for (Map.Entry<String, FunctionInfo> entry : functions.entrySet()) {
      if (entry.getKey().toLowerCase().startsWith(lowerPrefix)) {
        FunctionInfo info = entry.getValue();
        String label = entry.getKey() + "(" + info.paramSummary() + ") -> " + info.returnType;
        MenuItem item = new MenuItem(label);
        String funcName = entry.getKey();
        item.setOnAction(e -> insertFunction(funcName, info));
        items.add(item);
      }
    }

    if (lowerPrefix.startsWith("$")) {
      items.add(new SeparatorMenuItem());
      for (String suggestion : List.of(
          "$params.", "$player.id", "$player.type", "$player.balance")) {
        if (suggestion.toLowerCase().startsWith(lowerPrefix)) {
          MenuItem item = new MenuItem(suggestion);
          item.setOnAction(e -> insertText(suggestion));
          items.add(item);
        }
      }
    }

    if (!items.isEmpty()) {
      autocompleteMenu.getItems().setAll(items);
      autocompleteMenu.show(expressionField, Side.BOTTOM, 0, 0);
    }
  }

  private String extractCurrentWord(String text, int caretPos) {
    int start = caretPos;
    while (start > 0) {
      char c = text.charAt(start - 1);
      if (Character.isLetterOrDigit(c) || c == '_' || c == '$' || c == '.') {
        start--;
      } else {
        break;
      }
    }
    return text.substring(start, Math.min(caretPos, text.length()));
  }

  private void insertFunction(String name, FunctionInfo info) {
    StringBuilder sb = new StringBuilder(name);
    sb.append("(");
    for (int i = 0; i < info.paramNames.size(); i++) {
      if (i > 0) {
        sb.append(", ");
      }
      sb.append(info.paramNames.get(i));
    }
    sb.append(")");
    insertText(sb.toString());
  }

  private void insertText(String text) {
    int caret = expressionField.getCaretPosition();
    String current = expressionField.getText();
    int start = caret;
    while (start > 0) {
      char c = current.charAt(start - 1);
      if (Character.isLetterOrDigit(c) || c == '_' || c == '$' || c == '.') {
        start--;
      } else {
        break;
      }
    }
    String before = current.substring(0, start);
    String after = current.substring(caret);
    expressionField.setText(before + text + after);
    expressionField.positionCaret(before.length() + text.length());
  }

  private FlowPane buildQuickInsertButtons() {
    FlowPane pane = new FlowPane(6, 6);
    pane.setAlignment(Pos.CENTER_LEFT);

    for (OperatorInfo op : operators) {
      Button btn = new Button(op.symbol);
      btn.getStyleClass().add("expression-operator-btn");
      btn.setOnAction(e -> {
        String current = expressionField.getText();
        int caret = expressionField.getCaretPosition();
        String insertion = " " + op.symbol + " ";
        expressionField.setText(
            current.substring(0, caret) + insertion + current.substring(caret));
        expressionField.positionCaret(caret + insertion.length());
      });
      pane.getChildren().add(btn);
    }

    for (String quick : List.of("true", "false", "$params.", "$player.id")) {
      Button btn = new Button(quick);
      btn.getStyleClass().add("expression-quick-btn");
      btn.setOnAction(e -> {
        int caret = expressionField.getCaretPosition();
        String current = expressionField.getText();
        expressionField.setText(
            current.substring(0, caret) + quick + current.substring(caret));
        expressionField.positionCaret(caret + quick.length());
      });
      pane.getChildren().add(btn);
    }

    return pane;
  }

  private VBox buildFunctionReference() {
    VBox list = new VBox(2);
    list.getStyleClass().add("function-reference");

    for (Map.Entry<String, FunctionInfo> entry : functions.entrySet()) {
      FunctionInfo info = entry.getValue();
      String sig = entry.getKey() + "(" + info.paramSummary() + ")";
      Label sigLabel = new Label(sig + " -> " + info.returnType);
      sigLabel.getStyleClass().add("function-sig");
      Label descLabel = new Label("  " + info.description);
      descLabel.getStyleClass().add("function-desc");
      descLabel.setWrapText(true);

      Button insertBtn = new Button("Insert");
      insertBtn.getStyleClass().add("step-small-btn");
      String funcName = entry.getKey();
      insertBtn.setOnAction(e -> insertFunction(funcName, info));

      HBox row = new HBox(8, new VBox(sigLabel, descLabel), insertBtn);
      row.setAlignment(Pos.CENTER_LEFT);
      HBox.setHgrow(row.getChildren().getFirst(), Priority.ALWAYS);
      list.getChildren().add(row);
    }
    return list;
  }

  private void loadFunctionCatalog() {
    InputStream is = getClass().getResourceAsStream("/schemas/function_catalog.json");
    if (is == null) {
      return;
    }
    try (var reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
      JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
      for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
        String key = entry.getKey();
        if (key.startsWith("_")) {
          if ("_operators".equals(key) && entry.getValue().isJsonObject()) {
            loadOperators(entry.getValue().getAsJsonObject());
          }
          continue;
        }
        if (!entry.getValue().isJsonObject()) {
          continue;
        }
        JsonObject funcObj = entry.getValue().getAsJsonObject();
        String desc = funcObj.has("description") ? funcObj.get("description").getAsString() : "";
        String returnType =
            funcObj.has("returnType") ? funcObj.get("returnType").getAsString() : "any";
        String category =
            funcObj.has("category") ? funcObj.get("category").getAsString() : "other";

        List<String> paramNames = new ArrayList<>();
        List<String> paramTypes = new ArrayList<>();
        if (funcObj.has("params") && funcObj.get("params").isJsonArray()) {
          for (JsonElement pe : funcObj.getAsJsonArray("params")) {
            if (pe.isJsonObject()) {
              JsonObject po = pe.getAsJsonObject();
              paramNames.add(po.has("name") ? po.get("name").getAsString() : "arg");
              paramTypes.add(po.has("type") ? po.get("type").getAsString() : "any");
            }
          }
        }
        functions.put(key, new FunctionInfo(desc, returnType, category, paramNames, paramTypes));
      }
    } catch (Exception e) {
      // Non-fatal: autocomplete just won't have full function info
    }
  }

  private void loadOperators(JsonObject operatorsObj) {
    if (operatorsObj.has("items") && operatorsObj.get("items").isJsonArray()) {
      for (JsonElement item : operatorsObj.getAsJsonArray("items")) {
        if (item.isJsonObject()) {
          JsonObject op = item.getAsJsonObject();
          String symbol = op.has("symbol") ? op.get("symbol").getAsString() : "?";
          String desc = op.has("description") ? op.get("description").getAsString() : "";
          operators.add(new OperatorInfo(symbol, desc));
        }
      }
    }
  }

  private record FunctionInfo(
      String description, String returnType, String category,
      List<String> paramNames, List<String> paramTypes) {

    String paramSummary() {
      List<String> parts = new ArrayList<>();
      for (int i = 0; i < paramNames.size(); i++) {
        parts.add(paramNames.get(i));
      }
      return String.join(", ", parts);
    }
  }

  private record OperatorInfo(String symbol, String description) {}
}
