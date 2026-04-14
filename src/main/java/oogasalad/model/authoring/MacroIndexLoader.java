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
 * Loads {@code index.json} from a classpath folder such as {@code macros/decks} (tab-scoped macros).
 */
public final class MacroIndexLoader {

  private MacroIndexLoader() {}

  /**
   * @param scopePath path without leading slash, e.g. {@code "macros/decks"}
   * @return indexed macros, or empty if {@code index.json} is missing or invalid
   */
  public static List<MacroIndexEntry> load(String scopePath) {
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
        List<MacroIndexEntry> result = new ArrayList<>();
        for (JsonElement el : items) {
          if (!el.isJsonObject()) {
            continue;
          }
          JsonObject o = el.getAsJsonObject();
          if (!o.has("label") || !o.has("file")) {
            continue;
          }
          result.add(new MacroIndexEntry(o.get("label").getAsString(), o.get("file").getAsString()));
        }
        return List.copyOf(result);
      }
    } catch (Exception e) {
      return List.of();
    }
  }
}
