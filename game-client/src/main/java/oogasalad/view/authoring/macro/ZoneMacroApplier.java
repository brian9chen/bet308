package oogasalad.view.authoring.macro;

import com.google.gson.Gson;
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
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.view.authoring.ZoneMacroLoadTarget;

/**
 * Applies a Zones-tab macro JSON fragment: a top-level {@code "zones"} object (same shape as in a
 * full game file).
 *
 * @author Andrew Li
 * @author Brian Chen
 */
public final class ZoneMacroApplier {

  private static final Gson GSON = new Gson();

  private ZoneMacroApplier() {}

  /**
   * Parses the stream and replaces all zone definitions via {@link ZoneMacroLoadTarget#loadZones}
   */
  public static void apply(InputStream json, ZoneMacroLoadTarget panel) throws IOException {
    Objects.requireNonNull(json, "json stream must not be null");
    Objects.requireNonNull(panel, "panel must not be null");
    JsonObject root;
    try (InputStreamReader reader = new InputStreamReader(json, StandardCharsets.UTF_8)) {
      root = JsonParser.parseReader(reader).getAsJsonObject();
    }
    if (!root.has("zones") || !root.get("zones").isJsonObject()) {
      throw new IOException("Zone macro must include a \"zones\" object");
    }
    JsonObject zonesObj = root.getAsJsonObject("zones");
    Map<String, ZoneDefinition> map = new LinkedHashMap<>();
    for (Map.Entry<String, JsonElement> entry : zonesObj.entrySet()) {
      map.put(entry.getKey(), GSON.fromJson(entry.getValue(), ZoneDefinition.class));
    }
    panel.loadZones(map);
  }
}
