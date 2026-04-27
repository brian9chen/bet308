package oogasalad.view.authoring.macro;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.authoring.PoolDefinition;
import oogasalad.view.authoring.PoolMacroLoadTarget;

/**
 * Applies a pools-tab macro JSON fragment: top-level {@code pools} object (same shape as in a
 * full game definition).
 *
 * @author Andrew Li
 * @author Brian Chen
 */
public final class PoolMacroApplier {

  private PoolMacroApplier() {}

  /**
   * Parses the stream and updates the panel via {@link PoolMacroLoadTarget#load}
   */
  public static void apply(InputStream json, PoolMacroLoadTarget panel) throws IOException {
    Objects.requireNonNull(json, "json stream must not be null");
    Objects.requireNonNull(panel, "panel must not be null");
    JsonObject root;
    try (InputStreamReader reader = new InputStreamReader(json, StandardCharsets.UTF_8)) {
      root = JsonParser.parseReader(reader).getAsJsonObject();
    }
    if (!root.has("pools") || !root.get("pools").isJsonObject()) {
      throw new IOException("Pool macro must include a \"pools\" object");
    }
    panel.load(parsePools(root.getAsJsonObject("pools")));
  }

  private static Map<String, PoolDefinition> parsePools(JsonObject obj) {
    Map<String, PoolDefinition> result = new LinkedHashMap<>();
    for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
      if (!entry.getValue().isJsonObject()) {
        continue;
      }
      JsonObject poolObj = entry.getValue().getAsJsonObject();
      String id = entry.getKey();
      int initialValue = poolObj.has("initialValue") ? poolObj.get("initialValue").getAsInt() : 0;
      result.put(id, new PoolDefinition(id, initialValue));
    }
    return result;
  }
}
