package oogasalad.model.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.AiStrategy;
import oogasalad.util.ResourcePaths;
import oogasalad.model.authoring.CardEffect;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.DeckDefinition;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.authoring.GameParameter;
import oogasalad.model.authoring.profile.AiProfile;
import oogasalad.model.authoring.profile.EngineProfile;
import oogasalad.model.authoring.profile.TableLayout;
import oogasalad.model.authoring.Phase;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.PoolDefinition;
import oogasalad.model.authoring.Procedure;
import oogasalad.model.authoring.Step;
import oogasalad.model.authoring.StepDeserializer;
import oogasalad.model.authoring.TurnStructure;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.constants.GameDefaults;

/**
 * Loads a {@link GameDefinition} from a JSON file. Handles the custom {@link Step} deserialization
 * and optional card type generation from deck source files.
 *
 * @author Michael Lei
 */
public class GameDefinitionLoader {

  private static final String BUILTINS_RESOURCE = "/procedures/builtins.json";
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
    Map<String, CardEffect> cardEffects = parseCardEffects(root);
    TurnStructure turnStructure = parseTurnStructure(root);
    AiStrategy aiStrategy = parseAiStrategy(root);
    Map<String, Procedure> procedures = loadBuiltinProcedures();
    procedures.putAll(parseProcedures(root));
    GameMeta meta = parseMeta(root);
    Map<String, PoolDefinition> pools = parsePools(root);

    String deckSource = root.has("deckSource") ? root.get("deckSource").getAsString() : null;
    Map<String, List<Integer>> rankValues = parseRankValues(root);
    Map<String, List<Double>> authoringZoneLayout = parseAuthoringZoneLayout(root);

    return new GameDefinition(
        cardTypes, decks, zones, players, playerTemplate, params, phaseOrder, phases,
        cardEffects, turnStructure, aiStrategy, procedures, meta, pools, deckSource, rankValues,
        authoringZoneLayout);
  }

  private Map<String, List<Double>> parseAuthoringZoneLayout(JsonObject root) {
    Map<String, List<Double>> result = new LinkedHashMap<>();
    if (!root.has("authoringZoneLayout") || !root.get("authoringZoneLayout").isJsonObject()) {
      return result;
    }
    JsonObject obj = root.getAsJsonObject("authoringZoneLayout");
    for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
      if (!entry.getValue().isJsonArray()) {
        continue;
      }
      JsonArray arr = entry.getValue().getAsJsonArray();
      if (arr.size() < 2) {
        continue;
      }
      result.put(
          entry.getKey(),
          List.of(arr.get(0).getAsDouble(), arr.get(1).getAsDouble()));
    }
    return result;
  }

  /**
   * Builds {@link CardTemplate}s from a deck source file the same way as loading from JSON, merging
   * into a new map (authoring-time in-memory definitions use this with {@code deckSource} +
   * {@code rankValues}).
   *
   * @param baseDir directory used to resolve relative {@code deckSource} paths (e.g. game file parent)
   * @param deckSource path to the deck list JSON, or blank for an empty result
   * @param rankValues rank → numeric values (e.g. blackjack)
   */
  public Map<String, CardTemplate> synthesizeCardTypesFromDeckSource(
      Path baseDir, String deckSource, Map<String, List<Integer>> rankValues) {
    Map<String, CardTemplate> result = new LinkedHashMap<>();
    if (deckSource == null || deckSource.isBlank()) {
      return result;
    }
    if (baseDir == null) {
      return result;
    }
    try {
      generateCardTypesFromSource(baseDir, deckSource, rankValues, result);
    } catch (IOException e) {
      throw new RuntimeException("Failed to load deck source: " + deckSource, e);
    }
    return result;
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
      sourcePath = ResourcePaths.resolveDataPrefixPath(deckSourcePath);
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
            values = List.of(GameDefaults.DEFAULT_SINGLE_RANK_NUMERIC_VALUE);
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
        ZoneDefinition base = GSON.fromJson(entry.getValue(), ZoneDefinition.class);
        ZoneDefinition.EffectRole role = ZoneDefinition.EffectRole.NONE;
        if (entry.getValue().isJsonObject()) {
          JsonObject zoneObj = entry.getValue().getAsJsonObject();
          if (zoneObj.has("effectRole") && !zoneObj.get("effectRole").isJsonNull()) {
            role = ZoneDefinition.EffectRole.fromJson(zoneObj.get("effectRole").getAsString());
          }
        }
        result.put(entry.getKey(), new ZoneDefinition(
            base.id(), base.owner(), base.visibility(), base.ordering(), base.perPlayer(), role));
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

  // ── New declarative section parsers ─────────────────────────────────────────

  private Map<String, CardEffect> parseCardEffects(JsonObject root) {
    Map<String, CardEffect> result = new LinkedHashMap<>();
    if (!root.has("cardEffects") || !root.get("cardEffects").isJsonObject()) {
      return result;
    }
    JsonObject obj = root.getAsJsonObject("cardEffects");
    for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
      JsonObject effectObj = entry.getValue().getAsJsonObject();
      String trigger = effectObj.has("trigger") ? effectObj.get("trigger").getAsString() : "onPlay";
      List<CardEffect.EffectDescriptor> effects = new ArrayList<>();
      if (effectObj.has("effects") && effectObj.get("effects").isJsonArray()) {
        for (JsonElement e : effectObj.getAsJsonArray("effects")) {
          JsonObject eo = e.getAsJsonObject();
          String type = eo.get("type").getAsString();
          Map<String, Object> params = new LinkedHashMap<>();
          for (Map.Entry<String, JsonElement> pe : eo.entrySet()) {
            if (!"type".equals(pe.getKey())) {
              params.put(pe.getKey(), toJavaObject(pe.getValue()));
            }
          }
          effects.add(new CardEffect.EffectDescriptor(type, params));
        }
      }
      result.put(entry.getKey(), new CardEffect(trigger, effects));
    }
    return result;
  }

  private TurnStructure parseTurnStructure(JsonObject root) {
    if (!root.has("turnStructure") || !root.get("turnStructure").isJsonObject()) {
      return null;
    }
    JsonObject ts = root.getAsJsonObject("turnStructure");
    String order = getStringOr(ts, "order", "roundRobin");
    String directionVariable = getStringOr(ts, "directionVariable", null);
    String skipVariable = getStringOr(ts, "skipVariable", null);
    String drawPenaltyVariable = getStringOr(ts, "drawPenaltyVariable", null);

    Map<String, TurnStructure.TurnAction> turnActions = new LinkedHashMap<>();
    if (ts.has("turnActions") && ts.get("turnActions").isJsonObject()) {
      for (Map.Entry<String, JsonElement> entry : ts.getAsJsonObject("turnActions").entrySet()) {
        turnActions.put(entry.getKey(), parseTurnAction(entry.getValue().getAsJsonObject()));
      }
    }

    TurnStructure.WinCondition winCondition = null;
    if (ts.has("winCondition") && ts.get("winCondition").isJsonObject()) {
      JsonObject wc = ts.getAsJsonObject("winCondition");
      String type = wc.get("type").getAsString();
      Map<String, Object> wcParams = new LinkedHashMap<>();
      for (Map.Entry<String, JsonElement> e : wc.entrySet()) {
        if (!"type".equals(e.getKey())) {
          wcParams.put(e.getKey(), toJavaObject(e.getValue()));
        }
      }
      winCondition = new TurnStructure.WinCondition(type, wcParams);
    }

    TurnStructure.BustCondition bustCondition = null;
    if (ts.has("bustCondition") && ts.get("bustCondition").isJsonObject()) {
      JsonObject bc = ts.getAsJsonObject("bustCondition");
      String expression = bc.get("expression").getAsString();
      String result = getStringOr(bc, "result", "BUST");
      bustCondition = new TurnStructure.BustCondition(expression, result);
    }

    TurnStructure.DealerPhase dealerPhase = null;
    if (ts.has("dealerPhase") && ts.get("dealerPhase").isJsonObject()) {
      JsonObject dp = ts.getAsJsonObject("dealerPhase");
      boolean revealAll = dp.has("revealAll") && dp.get("revealAll").getAsBoolean();
      String hitUntil = getStringOr(dp, "hitUntil", null);
      String drawFrom = getStringOr(dp, "drawFrom", "drawPile");
      String hand = getStringOr(dp, "hand", "dealerHand");
      dealerPhase = new TurnStructure.DealerPhase(revealAll, hitUntil, drawFrom, hand);
    }

    return new TurnStructure(order, directionVariable, skipVariable, drawPenaltyVariable,
        turnActions, winCondition, bustCondition, dealerPhase);
  }

  private TurnStructure.TurnAction parseTurnAction(JsonObject obj) {
    TurnStructure.DrawSpec draw = null;
    if (obj.has("draw") && obj.get("draw").isJsonObject()) {
      JsonObject d = obj.getAsJsonObject("draw");
      String from = getStringOr(d, "from", "drawPile");
      String amount = getStringOr(d, "amount", "1");
      String face = getStringOr(d, "face", "up");
      draw = new TurnStructure.DrawSpec(from, amount, face);
    }
    String moveTo = getStringOr(obj, "moveTo", null);
    String matchCondition = getStringOr(obj, "matchCondition", null);
    boolean triggerCardEffects = obj.has("triggerCardEffects")
        && obj.get("triggerCardEffects").getAsBoolean();
    boolean doubleBet = obj.has("doubleBet") && obj.get("doubleBet").getAsBoolean();
    boolean endsTurn = obj.has("endsTurn") && obj.get("endsTurn").getAsBoolean();
    return new TurnStructure.TurnAction(draw, moveTo, matchCondition, triggerCardEffects,
        doubleBet, endsTurn);
  }

  private AiStrategy parseAiStrategy(JsonObject root) {
    if (!root.has("aiStrategy") || !root.get("aiStrategy").isJsonObject()) {
      return null;
    }
    JsonObject ai = root.getAsJsonObject("aiStrategy");
    String type = ai.get("type").getAsString();
    Map<String, Object> params = new LinkedHashMap<>();
    for (Map.Entry<String, JsonElement> e : ai.entrySet()) {
      if (!"type".equals(e.getKey())) {
        params.put(e.getKey(), toJavaObject(e.getValue()));
      }
    }
    return new AiStrategy(type, params);
  }

  private Map<String, Procedure> loadBuiltinProcedures() {
    Map<String, Procedure> result = new LinkedHashMap<>();
    InputStream is = getClass().getResourceAsStream(BUILTINS_RESOURCE);
    if (is == null) {
      return result;
    }
    try (Reader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
      JsonObject obj = JsonParser.parseReader(reader).getAsJsonObject();
      Type stepListType = new TypeToken<List<Step>>() {}.getType();
      for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
        JsonObject procObj = entry.getValue().getAsJsonObject();
        List<String> params = new ArrayList<>();
        if (procObj.has("params") && procObj.get("params").isJsonArray()) {
          for (JsonElement e : procObj.getAsJsonArray("params")) {
            params.add(e.getAsString());
          }
        }
        List<Step> steps = GSON.fromJson(procObj.getAsJsonArray("steps"), stepListType);
        result.put(entry.getKey(), new Procedure(params, steps != null ? steps : List.of()));
      }
    } catch (IOException e) {
      // Built-in procedures are optional; continue without them
    }
    return result;
  }

  private Map<String, Procedure> parseProcedures(JsonObject root) {
    Map<String, Procedure> result = new LinkedHashMap<>();
    if (!root.has("procedures") || !root.get("procedures").isJsonObject()) {
      return result;
    }
    Type stepListType = new TypeToken<List<Step>>() {}.getType();
    JsonObject obj = root.getAsJsonObject("procedures");
    for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
      JsonObject procObj = entry.getValue().getAsJsonObject();
      List<String> params = new ArrayList<>();
      if (procObj.has("params") && procObj.get("params").isJsonArray()) {
        for (JsonElement e : procObj.getAsJsonArray("params")) {
          params.add(e.getAsString());
        }
      }
      List<Step> steps = GSON.fromJson(procObj.getAsJsonArray("steps"), stepListType);
      result.put(entry.getKey(), new Procedure(params, steps != null ? steps : List.of()));
    }
    return result;
  }

  private GameMeta parseMeta(JsonObject root) {
    if (!root.has("meta") || !root.get("meta").isJsonObject()) {
      return null;
    }
    JsonObject m = root.getAsJsonObject("meta");
    String name = getStringOr(m, "name", "Untitled");
    String description = getStringOr(m, "description", "");
    int minPlayers = m.has("minPlayers") ? m.get("minPlayers").getAsInt() : 1;
    int maxPlayers = m.has("maxPlayers")
        ? m.get("maxPlayers").getAsInt()
        : GameDefaults.DEFAULT_MAX_PLAYERS;
    String category = getStringOr(m, "category", "general");
    String icon = getStringOr(m, "icon", null);
    EngineProfile engineProfile = EngineProfile.fromId(getStringOr(m, "engineProfile", null));
    AiProfile aiProfile = AiProfile.fromId(getStringOr(m, "aiProfile", null));
    TableLayout tableLayout = TableLayout.fromId(getStringOr(m, "tableLayout", null));
    return new GameMeta(name, description, minPlayers, maxPlayers, category, icon,
        engineProfile, aiProfile, tableLayout);
  }

  private Map<String, PoolDefinition> parsePools(JsonObject root) {
    Map<String, PoolDefinition> result = new LinkedHashMap<>();
    if (!root.has("pools") || !root.get("pools").isJsonObject()) {
      return result;
    }
    JsonObject obj = root.getAsJsonObject("pools");
    for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
      JsonObject poolObj = entry.getValue().getAsJsonObject();
      String id = entry.getKey();
      int initialValue = poolObj.has("initialValue") ? poolObj.get("initialValue").getAsInt() : 0;
      result.put(id, new PoolDefinition(id, initialValue));
    }
    return result;
  }

  // ── Utility ─────────────────────────────────────────────────────────────────

  private static String getStringOr(JsonObject obj, String key, String fallback) {
    if (obj.has(key) && obj.get(key).isJsonPrimitive()) {
      return obj.get(key).getAsString();
    }
    return fallback;
  }

  private static Object toJavaObject(JsonElement element) {
    if (element == null || element.isJsonNull()) {
      return null;
    }
    if (element.isJsonPrimitive()) {
      var p = element.getAsJsonPrimitive();
      if (p.isNumber()) {
        return p.getAsNumber();
      }
      if (p.isBoolean()) {
        return p.getAsBoolean();
      }
      return p.getAsString();
    }
    if (element.isJsonArray()) {
      List<Object> list = new ArrayList<>();
      for (JsonElement e : element.getAsJsonArray()) {
        list.add(toJavaObject(e));
      }
      return list;
    }
    if (element.isJsonObject()) {
      Map<String, Object> map = new LinkedHashMap<>();
      for (Map.Entry<String, JsonElement> e : element.getAsJsonObject().entrySet()) {
        map.put(e.getKey(), toJavaObject(e.getValue()));
      }
      return map;
    }
    return null;
  }
}
