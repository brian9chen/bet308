package oogasalad.model.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.DeckDefinition;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameParameter;
import oogasalad.model.authoring.Phase;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.Step;
import oogasalad.model.authoring.StepDeserializer;
import oogasalad.model.authoring.ZoneDefinition;

/**
 * Loads a {@link GameDefinition} from a JSON file. Handles the custom {@link Step} deserialization
 * and optional card type generation from deck source files.
 */
public class GameDefinitionLoader {

  private static final Gson GSON =
      new GsonBuilder().registerTypeAdapter(Step.class, new StepDeserializer()).create();

  /**
   * Loads a game definition from the given file path.
   *
   * @param path path to the game definition JSON
   * @return a fully populated {@link GameDefinition}
   * @throws IOException if the file cannot be read
   */
  public GameDefinition load(Path path) throws IOException {
    try (Reader reader = Files.newBufferedReader(path)) {
      JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
      return parse(root, path.getParent());
    }
  }

  /**
   * Loads a game definition from a JSON string.
   *
   * @param json the complete JSON string
   * @return a fully populated {@link GameDefinition}
   */
  public GameDefinition loadFromString(String json) {
    JsonObject root = JsonParser.parseString(json).getAsJsonObject();
    return parse(root, null);
  }

  private GameDefinition parse(JsonObject root, Path baseDir) {
    Map<String, CardTemplate> cardTypes = parseCardTypes(root, baseDir);
    Map<String, DeckDefinition> decks = parseDecks(root, cardTypes);
    Map<String, ZoneDefinition> zones = parseZones(root);
    Map<String, PlayerDefinition> players = parsePlayers(root);
    PlayerDefinition playerTemplate = parsePlayerTemplate(root);
    Map<String, GameParameter> params = parseParams(root);
    List<String> phaseOrder = parsePhaseOrder(root);
    Map<String, Phase> phases = parsePhases(root);

    return new GameDefinition(
        cardTypes, decks, zones, players, playerTemplate, params, phaseOrder, phases);
  }

  private Map<String, CardTemplate> parseCardTypes(JsonObject root, Path baseDir) {
    Map<String, CardTemplate> result = new LinkedHashMap<>();

    if (root.has("cardTypes") && root.get("cardTypes").isJsonObject()) {
      JsonObject obj = root.getAsJsonObject("cardTypes");
      for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
        result.put(entry.getKey(), GSON.fromJson(entry.getValue(), CardTemplate.class));
      }
    }

    if (root.has("deckSource") && baseDir != null) {
      String deckSourcePath = root.get("deckSource").getAsString();
      Map<String, List<Integer>> rankValues = parseRankValues(root);
      try {
        generateCardTypesFromSource(baseDir, deckSourcePath, rankValues, result);
      } catch (IOException e) {
        throw new RuntimeException("Failed to load deck source: " + deckSourcePath, e);
      }
    }

    return result;
  }

  private Map<String, List<Integer>> parseRankValues(JsonObject root) {
    Map<String, List<Integer>> result = new LinkedHashMap<>();
    if (!root.has("rankValues")) {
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

  private void generateCardTypesFromSource(
      Path baseDir,
      String deckSourcePath,
      Map<String, List<Integer>> rankValues,
      Map<String, CardTemplate> target)
      throws IOException {

    Path sourcePath = baseDir.resolve(deckSourcePath);
    if (!Files.exists(sourcePath)) {
      sourcePath = Path.of(deckSourcePath);
    }

    try (Reader reader = Files.newBufferedReader(sourcePath)) {
      JsonObject deckFile = JsonParser.parseReader(reader).getAsJsonObject();
      JsonArray cards = deckFile.getAsJsonArray("cards");

      for (JsonElement card : cards) {
        JsonObject co = card.getAsJsonObject();
        String suit = co.get("suit").getAsString();
        String rank = co.get("rank").getAsString();
        String id = rank.toLowerCase().replace(" ", "_") + "_of_" + suit.toLowerCase();

        List<Integer> values = rankValues.getOrDefault(rank, List.of());
        if (values.isEmpty()) {
          try {
            values = List.of(Integer.parseInt(rank));
          } catch (NumberFormatException e) {
            values = List.of(10);
          }
        }

        String color;
        if (co.has("color")) {
          color = co.get("color").getAsString();
        } else if ("Hearts".equals(suit) || "Diamonds".equals(suit)) {
          color = "red";
        } else if ("Clubs".equals(suit) || "Spades".equals(suit)) {
          color = "black";
        } else {
          color = suit.toLowerCase();
        }
        List<String> tags = new ArrayList<>();
        if ("Ace".equals(rank)) {
          tags.add("ace");
        }
        if ("Jack".equals(rank) || "Queen".equals(rank) || "King".equals(rank)) {
          tags.add("face");
        }

        target.put(
            id,
            new CardTemplate(
                id,
                rank + " of " + suit,
                suit,
                rank,
                color,
                values,
                tags,
                suit.toLowerCase() + "_" + rank.toLowerCase() + ".png",
                "card_back.png"));
      }
    }
  }

  private Map<String, DeckDefinition> parseDecks(
      JsonObject root, Map<String, CardTemplate> cardTypes) {
    Map<String, DeckDefinition> result = new LinkedHashMap<>();
    if (root.has("decks") && root.get("decks").isJsonObject()) {
      JsonObject obj = root.getAsJsonObject("decks");
      for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
        JsonObject deckObj = entry.getValue().getAsJsonObject();
        DeckDefinition parsed = GSON.fromJson(deckObj, DeckDefinition.class);

        if (parsed.cards() == null || parsed.cards().isEmpty()) {
          List<DeckDefinition.DeckEntry> entries = new ArrayList<>();
          for (String typeId : cardTypes.keySet()) {
            entries.add(new DeckDefinition.DeckEntry(typeId, 1));
          }
          parsed =
              new DeckDefinition(
                  parsed.id(), entries, parsed.shuffle(), parsed.draw(), parsed.reshuffle());
        }
        result.put(entry.getKey(), parsed);
      }
    } else if (root.has("deckSource")) {
      List<DeckDefinition.DeckEntry> entries = new ArrayList<>();
      for (String typeId : cardTypes.keySet()) {
        entries.add(new DeckDefinition.DeckEntry(typeId, 1));
      }
      result.put(
          "main",
          new DeckDefinition(
              "main",
              entries,
              new DeckDefinition.ShuffleConfig("random"),
              new DeckDefinition.DrawConfig("top"),
              new DeckDefinition.ReshuffleConfig(false)));
    }

    return result;
  }

  private Map<String, ZoneDefinition> parseZones(JsonObject root) {
    Map<String, ZoneDefinition> result = new LinkedHashMap<>();
    if (root.has("zones") && root.get("zones").isJsonObject()) {
      JsonObject obj = root.getAsJsonObject("zones");
      for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
        result.put(entry.getKey(), GSON.fromJson(entry.getValue(), ZoneDefinition.class));
      }
    }
    return result;
  }

  private Map<String, PlayerDefinition> parsePlayers(JsonObject root) {
    Map<String, PlayerDefinition> result = new LinkedHashMap<>();
    if (root.has("players") && root.get("players").isJsonObject()) {
      JsonObject obj = root.getAsJsonObject("players");
      for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
        result.put(entry.getKey(), GSON.fromJson(entry.getValue(), PlayerDefinition.class));
      }
    }
    return result;
  }

  private PlayerDefinition parsePlayerTemplate(JsonObject root) {
    if (root.has("playerTemplate")) {
      return GSON.fromJson(root.get("playerTemplate"), PlayerDefinition.class);
    }
    return null;
  }

  private Map<String, GameParameter> parseParams(JsonObject root) {
    Map<String, GameParameter> result = new LinkedHashMap<>();
    if (root.has("params") && root.get("params").isJsonObject()) {
      JsonObject obj = root.getAsJsonObject("params");
      for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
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
    }
    return result;
  }

  private List<String> parsePhaseOrder(JsonObject root) {
    List<String> result = new ArrayList<>();
    if (root.has("phaseOrder")) {
      for (JsonElement e : root.getAsJsonArray("phaseOrder")) {
        result.add(e.getAsString());
      }
    }
    return result;
  }

  private Map<String, Phase> parsePhases(JsonObject root) {
    Map<String, Phase> result = new LinkedHashMap<>();
    if (root.has("phases") && root.get("phases").isJsonObject()) {
      JsonObject obj = root.getAsJsonObject("phases");
      Type stepListType = new TypeToken<List<Step>>() {}.getType();
      for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
        JsonObject phaseObj = entry.getValue().getAsJsonObject();
        List<Step> steps = GSON.fromJson(phaseObj.getAsJsonArray("steps"), stepListType);
        result.put(entry.getKey(), new Phase(steps != null ? steps : List.of()));
      }
    }
    return result;
  }
}
