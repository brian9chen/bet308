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
import javafx.geometry.Side;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextField;

/**
 * Lightweight autocomplete helper for expression fields. Loads the function catalog and provides
 * contextual suggestions when attached to a {@link TextField}.
 *
 * @author Michael Lei
 */
public class ExpressionAutocomplete {

  private final Map<String, FunctionSummary> functions = new LinkedHashMap<>();
  private final ContextMenu menu = new ContextMenu();

  public ExpressionAutocomplete() {
    loadCatalog();
  }

  /**
   * Attaches autocomplete behavior to a text field. Typing triggers suggestions from the function
   * catalog, variable references, and operators.
   */
  public void attachTo(TextField field) {
    field.textProperty().addListener((obs, old, text) -> suggest(field, text));
    field.setOnKeyPressed(event -> {
      if (event.isControlDown() && "Space".equals(event.getCode().getName())) {
        suggest(field, field.getText());
        event.consume();
      }
    });
  }

  private void suggest(TextField field, String text) {
    menu.hide();
    if (text == null || text.isBlank()) {
      return;
    }
    int caret = field.getCaretPosition();
    String prefix = extractWord(text, caret);
    if (prefix.isEmpty()) {
      return;
    }

    List<MenuItem> items = new ArrayList<>();
    String lower = prefix.toLowerCase();

    for (Map.Entry<String, FunctionSummary> entry : functions.entrySet()) {
      if (entry.getKey().toLowerCase().startsWith(lower)) {
        FunctionSummary fs = entry.getValue();
        String label = entry.getKey() + "(" + fs.paramSummary + ") -> " + fs.returnType;
        MenuItem item = new MenuItem(label);
        String funcName = entry.getKey();
        String insert = funcName + "(" + fs.paramSummary + ")";
        item.setOnAction(e -> replaceWord(field, caret, prefix, insert));
        items.add(item);
      }
    }

    if (lower.startsWith("$")) {
      if (!items.isEmpty()) {
        items.add(new SeparatorMenuItem());
      }
      for (String s : List.of("$params.", "$player.id", "$player.type",
          "$player.balance", "$player.active", "$currentPlayer")) {
        if (s.toLowerCase().startsWith(lower)) {
          MenuItem item = new MenuItem(s);
          item.setOnAction(e -> replaceWord(field, caret, prefix, s));
          items.add(item);
        }
      }
    }

    if (!items.isEmpty()) {
      menu.getItems().setAll(items);
      menu.show(field, Side.BOTTOM, 0, 0);
    }
  }

  private String extractWord(String text, int caret) {
    int start = caret;
    while (start > 0) {
      char c = text.charAt(start - 1);
      if (Character.isLetterOrDigit(c) || c == '_' || c == '$' || c == '.') {
        start--;
      } else {
        break;
      }
    }
    return text.substring(start, Math.min(caret, text.length()));
  }

  private void replaceWord(TextField field, int caret, String word, String replacement) {
    String text = field.getText();
    int start = caret - word.length();
    String after = text.substring(caret);
    field.setText(text.substring(0, start) + replacement + after);
    field.positionCaret(start + replacement.length());
  }

  private void loadCatalog() {
    InputStream is = getClass().getResourceAsStream("/schemas/function_catalog.json");
    if (is == null) {
      return;
    }
    try (var reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
      JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
      for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
        if (entry.getKey().startsWith("_") || !entry.getValue().isJsonObject()) {
          continue;
        }
        JsonObject obj = entry.getValue().getAsJsonObject();
        String ret = obj.has("returnType") ? obj.get("returnType").getAsString() : "any";
        List<String> paramNames = new ArrayList<>();
        if (obj.has("params") && obj.get("params").isJsonArray()) {
          for (JsonElement pe : obj.getAsJsonArray("params")) {
            if (pe.isJsonObject() && pe.getAsJsonObject().has("name")) {
              paramNames.add(pe.getAsJsonObject().get("name").getAsString());
            }
          }
        }
        functions.put(entry.getKey(), new FunctionSummary(ret, String.join(", ", paramNames)));
      }
    } catch (Exception e) {
      // Non-fatal
    }
  }

  private record FunctionSummary(String returnType, String paramSummary) {}
}
