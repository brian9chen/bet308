package oogasalad.model.authoring;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads {@code index.json} from a classpath folder such as {@code macros/decks} (tab-scoped
 * macros).
 */
public final class MacroIndexLoader {

  private MacroIndexLoader() {}

  /**
   * @param scopePath path without leading slash, e.g. {@code "macros/decks"}
   * @return indexed macros, or empty if {@code index.json} is missing or invalid
   */
  public static List<MacroIndexItem> load(String scopePath) {
    String resourcePath = "/" + scopePath + "/index.json";
    try (InputStream in = MacroIndexLoader.class.getResourceAsStream(resourcePath)) {
      if (in == null) {
        return List.of();
      }
      try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        if (!root.has("items") || !root.get("items").isJsonArray()) {
          return List.of();
        }
        JsonArray items = root.getAsJsonArray("items");
        List<MacroIndexItem> result = new ArrayList<>();
        for (JsonElement el : items) {
          if (!el.isJsonObject()) {
            continue;
          }
          JsonObject o = el.getAsJsonObject();
          if (!o.has("label") || !o.has("file")) {
            continue;
          }
          String label = o.get("label").getAsString();
          String file = o.get("file").getAsString();
          List<MacroParameterSpec> params = parseParameters(o);
          result.add(new MacroIndexItem(label, file, params));
        }
        return List.copyOf(result);
      }
    } catch (Exception e) {
      return List.of();
    }
  }

  private static List<MacroParameterSpec> parseParameters(JsonObject item) {
    if (!item.has("parameters") || !item.get("parameters").isJsonArray()) {
      return List.of();
    }
    JsonArray arr = item.getAsJsonArray("parameters");
    List<MacroParameterSpec> out = new ArrayList<>();
    for (JsonElement el : arr) {
      if (!el.isJsonObject()) {
        continue;
      }
      JsonObject p = el.getAsJsonObject();
      if (!p.has("key") || !p.has("type") || !p.has("label")) {
        continue;
      }
      String key = p.get("key").getAsString();
      MacroParameterType type = MacroParameterType.fromWire(p.get("type").getAsString());
      String label = p.get("label").getAsString();
      String def = p.has("default") ? p.get("default").getAsString() : null;
      out.add(new MacroParameterSpec(key, type, label, def));
    }
    return List.copyOf(out);
  }
}
