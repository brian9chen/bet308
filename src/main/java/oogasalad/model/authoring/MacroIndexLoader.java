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
      List<String> options = parseOptions(p, type);
      if (type == MacroParameterType.CHOICE && options.isEmpty()) {
        continue;
      }
      out.add(new MacroParameterSpec(key, type, label, def, options));
    }
    return List.copyOf(out);
  }

  /** For {@link MacroParameterType#CHOICE}, reads {@code options}; otherwise returns an empty list. */
  private static List<String> parseOptions(JsonObject p, MacroParameterType type) {
    if (type != MacroParameterType.CHOICE) {
      return List.of();
    }
    if (!p.has("options") || !p.get("options").isJsonArray()) {
      return List.of();
    }
    JsonArray arr = p.getAsJsonArray("options");
    List<String> out = new ArrayList<>();
    for (JsonElement el : arr) {
      if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
        String s = el.getAsString().trim();
        if (!s.isEmpty()) {
          out.add(s);
        }
      }
    }
    return List.copyOf(out);
  }
}
