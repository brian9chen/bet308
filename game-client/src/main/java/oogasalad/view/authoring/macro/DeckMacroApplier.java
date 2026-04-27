package oogasalad.view.authoring.macro;

import com.google.gson.Gson;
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
import oogasalad.model.authoring.DeckDefinition;
import oogasalad.view.authoring.TableCanvasPanel;

/**
 * Applies a deck-tab macro JSON fragment: {@code deckSource}, {@code rankValues}, {@code decks}
 * (same keys as a full game file).
 *
 * @author Brian Chen
 */
public final class DeckMacroApplier {

  private static final Gson GSON = new Gson();

  private DeckMacroApplier() {}

  /**
   * Parses the stream and updates the panel via {@link TableCanvasPanel#loadDecks}.
   */
  public static void apply(InputStream json, TableCanvasPanel panel) throws IOException {
    Objects.requireNonNull(json, "json stream must not be null");
    Objects.requireNonNull(panel, "panel must not be null");
    JsonObject root;
    try (InputStreamReader reader = new InputStreamReader(json, StandardCharsets.UTF_8)) {
      root = JsonParser.parseReader(reader).getAsJsonObject();
    }
    if (!root.has("deckSource")) {
      throw new IOException("Deck macro must include deckSource");
    }
    String deckSource = root.get("deckSource").getAsString();
    Map<String, List<Integer>> rankValues = parseRankValues(root);
    Map<String, DeckDefinition> decks = parseDecks(root);
    panel.loadDecks(decks, deckSource, rankValues);
  }

  private static Map<String, List<Integer>> parseRankValues(JsonObject root) {
    Map<String, List<Integer>> result = new LinkedHashMap<>();
    if (!root.has("rankValues") || !root.get("rankValues").isJsonObject()) {
      return result;
    }
    JsonObject rv = root.getAsJsonObject("rankValues");
    for (Map.Entry<String, JsonElement> entry : rv.entrySet()) {
      List<Integer> values = new ArrayList<>();
      for (JsonElement e : entry.getValue().getAsJsonArray()) {
        values.add(e.getAsInt());
      }
      result.put(entry.getKey(), values);
    }
    return result;
  }

  private static Map<String, DeckDefinition> parseDecks(JsonObject root) {
    Map<String, DeckDefinition> result = new LinkedHashMap<>();
    if (!root.has("decks") || !root.get("decks").isJsonObject()) {
      return result;
    }
    JsonObject obj = root.getAsJsonObject("decks");
    for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
      result.put(entry.getKey(), GSON.fromJson(entry.getValue(), DeckDefinition.class));
    }
    return result;
  }
}
