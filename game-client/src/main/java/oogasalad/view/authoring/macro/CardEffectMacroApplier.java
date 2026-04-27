package oogasalad.view.authoring.macro;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.authoring.CardEffect;
import oogasalad.model.authoring.CardEffect.EffectDescriptor;
import oogasalad.view.authoring.CardEffectsPanel;

/**
 * Applies a card-effects-tab macro JSON fragment with a top-level {@code cardEffects} object —
 * the same shape used inside a full game definition. Each rank entry is merged into the panel
 * via {@link CardEffectsPanel#merge(Map)} so authors can stack multiple macros (e.g. apply the
 * "UNO Skip" macro and then the "UNO Reverse" macro on the same game) without losing prior work.
 *
 * <p>Each card effect descriptor may carry parameters either inline (e.g. {@code "amount": 2})
 * or under a {@code "params"} object; both forms are accepted, mirroring how {@code GameLoader}
 * reads {@code cardEffects}.
 *
 * @author Brian Chen
 */
public final class CardEffectMacroApplier {

  private CardEffectMacroApplier() {}

  /** Parses {@code json} and merges every {@code cardEffects} entry into {@code panel}. */
  public static void apply(InputStream json, CardEffectsPanel panel) throws IOException {
    Objects.requireNonNull(json, "json stream must not be null");
    Objects.requireNonNull(panel, "panel must not be null");
    JsonObject root;
    try (InputStreamReader reader = new InputStreamReader(json, StandardCharsets.UTF_8)) {
      root = JsonParser.parseReader(reader).getAsJsonObject();
    }
    if (!root.has("cardEffects") || !root.get("cardEffects").isJsonObject()) {
      throw new IOException("Card effect macro must include a \"cardEffects\" object");
    }
    panel.merge(parseCardEffects(root.getAsJsonObject("cardEffects")));
  }

  private static Map<String, CardEffect> parseCardEffects(JsonObject obj) {
    Map<String, CardEffect> out = new LinkedHashMap<>();
    for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
      if (!entry.getValue().isJsonObject()) {
        continue;
      }
      JsonObject effObj = entry.getValue().getAsJsonObject();
      String trigger = effObj.has("trigger") ? effObj.get("trigger").getAsString() : "onPlay";
      List<EffectDescriptor> descriptors = new ArrayList<>();
      if (effObj.has("effects") && effObj.get("effects").isJsonArray()) {
        JsonArray arr = effObj.getAsJsonArray("effects");
        for (JsonElement el : arr) {
          if (el.isJsonObject()) {
            descriptors.add(parseDescriptor(el.getAsJsonObject()));
          }
        }
      }
      out.put(entry.getKey(), new CardEffect(trigger, descriptors));
    }
    return out;
  }

  private static EffectDescriptor parseDescriptor(JsonObject obj) {
    String type = obj.has("type") ? obj.get("type").getAsString() : "";
    Map<String, Object> params = new LinkedHashMap<>();
    if (obj.has("params") && obj.get("params").isJsonObject()) {
      JsonObject p = obj.getAsJsonObject("params");
      for (Map.Entry<String, JsonElement> e : p.entrySet()) {
        params.put(e.getKey(), unwrap(e.getValue()));
      }
    }
    for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
      String key = e.getKey();
      if ("type".equals(key) || "params".equals(key)) {
        continue;
      }
      params.put(key, unwrap(e.getValue()));
    }
    return new EffectDescriptor(type, params);
  }

  private static Object unwrap(JsonElement el) {
    if (el == null || el.isJsonNull()) {
      return null;
    }
    if (el.isJsonPrimitive()) {
      var p = el.getAsJsonPrimitive();
      if (p.isBoolean()) {
        return p.getAsBoolean();
      }
      if (p.isNumber()) {
        Number n = p.getAsNumber();
        double d = n.doubleValue();
        return d == Math.rint(d) && !Double.isInfinite(d) ? Integer.valueOf((int) d) : d;
      }
      return p.getAsString();
    }
    return el.toString();
  }
}
