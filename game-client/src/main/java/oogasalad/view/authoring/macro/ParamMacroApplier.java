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
import oogasalad.model.authoring.GameParameter;
import oogasalad.view.authoring.ParamMacroLoadTarget;

/**
 * Applies a parameters-tab macro JSON fragment: top-level {@code params} object (same shape as
 * in a full game definition).
 *
 * @author Andrew Li
 * @author Brian Chen
 */
public final class ParamMacroApplier {

  private ParamMacroApplier() {}

  /**
   * Parses the stream and updates the panel via {@link ParamMacroLoadTarget#load}
   */
  public static void apply(InputStream json, ParamMacroLoadTarget panel) throws IOException {
    Objects.requireNonNull(json, "json stream must not be null");
    Objects.requireNonNull(panel, "panel must not be null");
    JsonObject root;
    try (InputStreamReader reader = new InputStreamReader(json, StandardCharsets.UTF_8)) {
      root = JsonParser.parseReader(reader).getAsJsonObject();
    }
    if (!root.has("params") || !root.get("params").isJsonObject()) {
      throw new IOException("Parameter macro must include a \"params\" object");
    }
    panel.load(parseParams(root.getAsJsonObject("params")));
  }

  private static Map<String, GameParameter> parseParams(JsonObject obj) {
    Map<String, GameParameter> result = new LinkedHashMap<>();
    for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
      if (!entry.getValue().isJsonObject()) {
        continue;
      }
      JsonObject paramObj = entry.getValue().getAsJsonObject();
      String type = paramObj.has("type") ? paramObj.get("type").getAsString() : "number";
      Object defaultValue = null;
      if (paramObj.has("default")) {
        JsonElement def = paramObj.get("default");
        defaultValue =
            switch (type) {
              case "number" -> def.getAsNumber();
              case "boolean" -> def.getAsBoolean();
              default -> def.getAsString();
            };
      }
      result.put(entry.getKey(), new GameParameter(type, defaultValue));
    }
    return result;
  }
}
