package oogasalad.model.authoring.macro;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Loads {@code index.json} from a classpath folder such as {@code macros/decks} (tab-scoped
 * macros). Each index item maps to a {@link MacroIndexItem} with optional parameters.
 *
 * <p>Returns an empty list when the resource is missing or the JSON is malformed. Individual items
 * with invalid fields are skipped (logged at WARNING) rather than failing the entire load.
 *
 * @author Andrew Li
 */
public final class MacroIndexLoader {

  private static final Logger LOG = Logger.getLogger(MacroIndexLoader.class.getName());

  private MacroIndexLoader() {}

  /**
   * @param scopePath path without leading slash, e.g. {@code "macros/decks"}
   * @return indexed macros, or empty if {@code index.json} is missing or unparseable
   */
  public static List<MacroIndexItem> load(String scopePath) {
    String resourcePath = "/" + scopePath + "/index.json";
    try (InputStream in = MacroIndexLoader.class.getResourceAsStream(resourcePath)) {
      if (in == null) {
        return List.of();
      }
      try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
        return parseIndex(reader);
      }
    } catch (IOException | JsonSyntaxException e) {
      LOG.log(Level.WARNING, "Failed to load macro index at " + resourcePath, e);
      return List.of();
    }
  }

  private static List<MacroIndexItem> parseIndex(InputStreamReader reader) {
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
      if (!hasString(o, "label") || !hasString(o, "file")) {
        continue;
      }
      String label = o.get("label").getAsString();
      String file = o.get("file").getAsString();
      String game = hasString(o, "game") ? o.get("game").getAsString() : null;
      List<MacroParameterSpec> params = parseParameters(o);
      result.add(new MacroIndexItem(label, file, game, params));
    }
    return List.copyOf(result);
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
      MacroParameterSpec spec = parseSingleParameter(el.getAsJsonObject());
      if (spec != null) {
        out.add(spec);
      }
    }
    return List.copyOf(out);
  }

  /**
   * @return a valid spec, or {@code null} if the parameter entry is malformed or the type is
   *     unrecognized
   */
  private static MacroParameterSpec parseSingleParameter(JsonObject p) {
    if (!hasString(p, "key") || !hasString(p, "type") || !hasString(p, "label")) {
      return null;
    }
    MacroParameterType type;
    try {
      type = MacroParameterType.fromWire(p.get("type").getAsString());
    } catch (IllegalArgumentException e) {
      LOG.log(Level.WARNING, "Skipping parameter with unknown type", e);
      return null;
    }
    String key = p.get("key").getAsString();
    String label = p.get("label").getAsString();
    String def = hasString(p, "default") ? p.get("default").getAsString() : null;
    List<String> options = parseOptions(p, type);
    if (type == MacroParameterType.CHOICE && options.isEmpty()) {
      return null;
    }
    return new MacroParameterSpec(key, type, label, def, options);
  }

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

  private static boolean hasString(JsonObject obj, String key) {
    return obj.has(key)
        && obj.get(key).isJsonPrimitive()
        && obj.getAsJsonPrimitive(key).isString();
  }
}
