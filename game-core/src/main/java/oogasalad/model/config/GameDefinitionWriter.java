package oogasalad.model.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.AiStrategy;
import oogasalad.model.authoring.CardEffect;
import oogasalad.model.authoring.DeckDefinition;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.authoring.GameParameter;
import oogasalad.model.authoring.Phase;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.PoolDefinition;
import oogasalad.model.authoring.Procedure;
import oogasalad.model.authoring.Step;
import oogasalad.model.authoring.ZoneDefinition;

/**
 * Serializes a {@link GameDefinition} back to JSON. This is the inverse of
 * {@link GameDefinitionLoader} and is essential for the authoring environment to save games.
 *
 * @author Michael Lei
 */
public class GameDefinitionWriter {

  private static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().create();

  /**
   * Writes a game definition to a file.
   *
   * @param definition the game definition to serialize
   * @param path the file path to write to
   * @throws IOException if the file cannot be written
   */
  public void write(GameDefinition definition, Path path) throws IOException {
    try (Writer writer = Files.newBufferedWriter(path)) {
      writer.write(toJson(definition));
    }
  }

  /**
   * Serializes a game definition to a formatted JSON string.
   */
  public String toJson(GameDefinition definition) {
    JsonObject root = new JsonObject();

    writeMeta(root, definition.meta());
    writeDeckSource(root, definition.deckSource());
    writeRankValues(root, definition.rankValues());
    writeAuthoringZoneLayout(root, definition.authoringZoneLayout());
    writeDecks(root, definition.decks());
    writeZones(root, definition.zones());
    writePlayers(root, definition.players(), definition.playerTemplate());
    writeParams(root, definition.params());
    writeCardEffects(root, definition.cardEffects());
    writePools(root, definition.pools());
    writeAiStrategy(root, definition.aiStrategy());
    writeProcedures(root, definition.procedures());
    writePhaseOrder(root, definition.phaseOrder());
    writePhases(root, definition.phases());

    return PRETTY_GSON.toJson(root);
  }

  private void writeMeta(JsonObject root, GameMeta meta) {
    if (meta == null) {
      return;
    }
    JsonObject obj = new JsonObject();
    obj.addProperty("name", meta.name());
    obj.addProperty("description", meta.description());
    obj.addProperty("minPlayers", meta.minPlayers());
    obj.addProperty("maxPlayers", meta.maxPlayers());
    obj.addProperty("category", meta.category());
    if (meta.icon() != null) {
      obj.addProperty("icon", meta.icon());
    }
    obj.addProperty("engineProfile", meta.engineProfile().id());
    obj.addProperty("aiProfile", meta.aiProfile().id());
    obj.addProperty("tableLayout", meta.tableLayout().id());
    root.add("meta", obj);
  }

  private void writeDeckSource(JsonObject root, String deckSource) {
    if (deckSource != null && !deckSource.isBlank()) {
      root.addProperty("deckSource", deckSource);
    }
  }

  private void writeRankValues(JsonObject root, Map<String, List<Integer>> rankValues) {
    if (rankValues == null || rankValues.isEmpty()) {
      return;
    }
    JsonObject obj = new JsonObject();
    for (Map.Entry<String, List<Integer>> entry : rankValues.entrySet()) {
      JsonArray arr = new JsonArray();
      for (Integer v : entry.getValue()) {
        arr.add(v);
      }
      obj.add(entry.getKey(), arr);
    }
    root.add("rankValues", obj);
  }

  private void writeAuthoringZoneLayout(JsonObject root, Map<String, List<Double>> layout) {
    if (layout == null || layout.isEmpty()) {
      return;
    }
    JsonObject obj = new JsonObject();
    for (Map.Entry<String, List<Double>> entry : layout.entrySet()) {
      JsonArray arr = new JsonArray();
      for (Double v : entry.getValue()) {
        arr.add(v);
      }
      obj.add(entry.getKey(), arr);
    }
    root.add("authoringZoneLayout", obj);
  }

  private void writeDecks(JsonObject root, Map<String, DeckDefinition> decks) {
    if (decks == null || decks.isEmpty()) {
      return;
    }
    JsonObject obj = new JsonObject();
    for (Map.Entry<String, DeckDefinition> entry : decks.entrySet()) {
      DeckDefinition d = entry.getValue();
      JsonObject deckObj = new JsonObject();
      deckObj.addProperty("id", d.id());

      if (d.cards() != null && !d.cards().isEmpty()) {
        JsonArray cards = new JsonArray();
        for (DeckDefinition.DeckEntry de : d.cards()) {
          JsonObject cardEntry = new JsonObject();
          cardEntry.addProperty("cardTypeId", de.cardTypeId());
          cardEntry.addProperty("count", de.count());
          cards.add(cardEntry);
        }
        deckObj.add("cards", cards);
      }

      if (d.shuffle() != null) {
        JsonObject shuffle = new JsonObject();
        shuffle.addProperty("strategy", d.shuffle().strategy());
        deckObj.add("shuffle", shuffle);
      }
      if (d.draw() != null) {
        JsonObject draw = new JsonObject();
        draw.addProperty("from", d.draw().from());
        deckObj.add("draw", draw);
      }
      if (d.reshuffle() != null) {
        JsonObject reshuffle = new JsonObject();
        reshuffle.addProperty("whenEmpty", d.reshuffle().whenEmpty());
        deckObj.add("reshuffle", reshuffle);
      }
      obj.add(entry.getKey(), deckObj);
    }
    root.add("decks", obj);
  }

  private void writeZones(JsonObject root, Map<String, ZoneDefinition> zones) {
    if (zones == null || zones.isEmpty()) {
      return;
    }
    JsonObject obj = new JsonObject();
    for (Map.Entry<String, ZoneDefinition> entry : zones.entrySet()) {
      ZoneDefinition z = entry.getValue();
      JsonObject zoneObj = new JsonObject();
      zoneObj.addProperty("id", z.id());
      if (z.owner() != null) {
        zoneObj.addProperty("owner", z.owner());
      } else {
        zoneObj.add("owner", JsonNull.INSTANCE);
      }
      if (z.visibility() != null) {
        JsonObject vis = new JsonObject();
        for (Map.Entry<String, String> ve : z.visibility().entrySet()) {
          vis.addProperty(ve.getKey(), ve.getValue());
        }
        zoneObj.add("visibility", vis);
      }
      zoneObj.addProperty("ordering", z.ordering());
      zoneObj.addProperty("perPlayer", z.perPlayer());
      if (z.effectRole() != null && z.effectRole() != ZoneDefinition.EffectRole.NONE) {
        zoneObj.addProperty("effectRole", z.effectRole().name());
      }
      obj.add(entry.getKey(), zoneObj);
    }
    root.add("zones", obj);
  }

  private void writePlayers(
      JsonObject root, Map<String, PlayerDefinition> players, PlayerDefinition template) {
    if (players != null && !players.isEmpty()) {
      JsonObject obj = new JsonObject();
      for (Map.Entry<String, PlayerDefinition> entry : players.entrySet()) {
        obj.add(entry.getKey(), playerToJson(entry.getValue()));
      }
      root.add("players", obj);
    }
    if (template != null) {
      root.add("playerTemplate", playerToJson(template));
    }
  }

  private JsonObject playerToJson(PlayerDefinition p) {
    JsonObject obj = new JsonObject();
    if (p.id() != null) {
      obj.addProperty("id", p.id());
    } else {
      obj.add("id", JsonNull.INSTANCE);
    }
    obj.addProperty("role", p.role());
    obj.addProperty("type", p.type());
    obj.addProperty("balance", p.balance());
    return obj;
  }

  private void writeParams(JsonObject root, Map<String, GameParameter> params) {
    if (params == null || params.isEmpty()) {
      return;
    }
    JsonObject obj = new JsonObject();
    for (Map.Entry<String, GameParameter> entry : params.entrySet()) {
      GameParameter gp = entry.getValue();
      JsonObject paramObj = new JsonObject();
      paramObj.addProperty("type", gp.type());
      if (gp.defaultValue() != null) {
        paramObj.add("default", toJsonPrimitive(gp.defaultValue()));
      }
      obj.add(entry.getKey(), paramObj);
    }
    root.add("params", obj);
  }

  private void writePools(JsonObject root, Map<String, PoolDefinition> pools) {
    if (pools == null || pools.isEmpty()) {
      return;
    }
    JsonObject obj = new JsonObject();
    for (Map.Entry<String, PoolDefinition> entry : pools.entrySet()) {
      JsonObject poolObj = new JsonObject();
      poolObj.addProperty("initialValue", entry.getValue().initialValue());
      obj.add(entry.getKey(), poolObj);
    }
    root.add("pools", obj);
  }

  private void writeCardEffects(JsonObject root, Map<String, CardEffect> cardEffects) {
    if (cardEffects == null || cardEffects.isEmpty()) {
      return;
    }
    JsonObject obj = new JsonObject();
    for (Map.Entry<String, CardEffect> entry : cardEffects.entrySet()) {
      CardEffect ce = entry.getValue();
      JsonObject effectObj = new JsonObject();
      effectObj.addProperty("trigger", ce.trigger() != null ? ce.trigger() : "onPlay");
      JsonArray effects = new JsonArray();
      if (ce.effects() != null) {
        for (CardEffect.EffectDescriptor ed : ce.effects()) {
          JsonObject edObj = new JsonObject();
          edObj.addProperty("type", ed.type());
          if (ed.params() != null) {
            for (Map.Entry<String, Object> pe : ed.params().entrySet()) {
              edObj.add(pe.getKey(), toJsonElement(pe.getValue()));
            }
          }
          effects.add(edObj);
        }
      }
      effectObj.add("effects", effects);
      obj.add(entry.getKey(), effectObj);
    }
    root.add("cardEffects", obj);
  }

  private void writeAiStrategy(JsonObject root, AiStrategy ai) {
    if (ai == null) {
      return;
    }
    JsonObject obj = new JsonObject();
    obj.addProperty("type", ai.type());
    if (ai.params() != null) {
      for (Map.Entry<String, Object> e : ai.params().entrySet()) {
        obj.add(e.getKey(), toJsonElement(e.getValue()));
      }
    }
    root.add("aiStrategy", obj);
  }

  private void writeProcedures(JsonObject root, Map<String, Procedure> procedures) {
    if (procedures == null || procedures.isEmpty()) {
      return;
    }
    JsonObject obj = new JsonObject();
    for (Map.Entry<String, Procedure> entry : procedures.entrySet()) {
      Procedure proc = entry.getValue();
      JsonObject procObj = new JsonObject();

      JsonArray params = new JsonArray();
      if (proc.params() != null) {
        for (String p : proc.params()) {
          params.add(p);
        }
      }
      procObj.add("params", params);
      procObj.add("steps", stepsToJson(proc.steps()));
      obj.add(entry.getKey(), procObj);
    }
    root.add("procedures", obj);
  }

  private void writePhaseOrder(JsonObject root, List<String> phaseOrder) {
    if (phaseOrder == null || phaseOrder.isEmpty()) {
      return;
    }
    JsonArray arr = new JsonArray();
    for (String phase : phaseOrder) {
      arr.add(phase);
    }
    root.add("phaseOrder", arr);
  }

  private void writePhases(JsonObject root, Map<String, Phase> phases) {
    if (phases == null || phases.isEmpty()) {
      return;
    }
    JsonObject obj = new JsonObject();
    for (Map.Entry<String, Phase> entry : phases.entrySet()) {
      JsonObject phaseObj = new JsonObject();
      phaseObj.add("steps", stepsToJson(entry.getValue().steps()));
      obj.add(entry.getKey(), phaseObj);
    }
    root.add("phases", obj);
  }

  private JsonArray stepsToJson(List<Step> steps) {
    JsonArray arr = new JsonArray();
    if (steps == null) {
      return arr;
    }
    for (Step step : steps) {
      arr.add(stepToJson(step));
    }
    return arr;
  }

  private JsonObject stepToJson(Step step) {
    return switch (step) {
      case Step.Action a -> actionToJson(a);
      case Step.ForEach f -> forEachToJson(f);
      case Step.If i -> ifToJson(i);
      case Step.While w -> whileToJson(w);
      case Step.Call c -> callToJson(c);
    };
  }

  private JsonObject actionToJson(Step.Action action) {
    JsonObject obj = new JsonObject();
    obj.addProperty("type", "action");
    obj.addProperty("action", action.action());
    if (action.params() != null) {
      for (Map.Entry<String, Object> entry : action.params().entrySet()) {
        obj.add(entry.getKey(), toJsonElement(entry.getValue()));
      }
    }
    return obj;
  }

  private JsonObject forEachToJson(Step.ForEach forEach) {
    JsonObject obj = new JsonObject();
    obj.addProperty("type", "forEach");
    obj.addProperty("target", forEach.target());
    obj.addProperty("variable", forEach.variable());
    if (forEach.where() != null) {
      obj.addProperty("where", forEach.where());
    }
    obj.add("steps", stepsToJson(forEach.steps()));
    return obj;
  }

  private JsonObject ifToJson(Step.If ifStep) {
    JsonObject obj = new JsonObject();
    obj.addProperty("type", "if");
    obj.addProperty("condition", ifStep.condition());
    obj.add("then", stepsToJson(ifStep.thenSteps()));
    if (ifStep.elseSteps() != null && !ifStep.elseSteps().isEmpty()) {
      obj.add("else", stepsToJson(ifStep.elseSteps()));
    }
    return obj;
  }

  private JsonObject whileToJson(Step.While whileStep) {
    JsonObject obj = new JsonObject();
    obj.addProperty("type", "while");
    obj.addProperty("condition", whileStep.condition());
    obj.add("steps", stepsToJson(whileStep.steps()));
    return obj;
  }

  private JsonObject callToJson(Step.Call call) {
    JsonObject obj = new JsonObject();
    obj.addProperty("type", "call");
    obj.addProperty("procedure", call.procedure());
    if (call.args() != null && !call.args().isEmpty()) {
      JsonObject args = new JsonObject();
      for (Map.Entry<String, Object> entry : call.args().entrySet()) {
        args.add(entry.getKey(), toJsonElement(entry.getValue()));
      }
      obj.add("args", args);
    }
    return obj;
  }

  private JsonElement toJsonElement(Object value) {
    if (value == null) {
      return JsonNull.INSTANCE;
    }
    if (value instanceof Boolean b) {
      return new JsonPrimitive(b);
    }
    if (value instanceof Number n) {
      return new JsonPrimitive(n);
    }
    if (value instanceof String s) {
      return new JsonPrimitive(s);
    }
    if (value instanceof List<?> list) {
      JsonArray arr = new JsonArray();
      for (Object item : list) {
        arr.add(toJsonElement(item));
      }
      return arr;
    }
    if (value instanceof Map<?, ?> map) {
      JsonObject obj = new JsonObject();
      for (Map.Entry<?, ?> entry : map.entrySet()) {
        obj.add(String.valueOf(entry.getKey()), toJsonElement(entry.getValue()));
      }
      return obj;
    }
    return new JsonPrimitive(String.valueOf(value));
  }

  private JsonElement toJsonPrimitive(Object value) {
    if (value instanceof Boolean b) {
      return new JsonPrimitive(b);
    }
    if (value instanceof Number n) {
      return new JsonPrimitive(n);
    }
    if (value instanceof String s) {
      return new JsonPrimitive(s);
    }
    return new JsonPrimitive(String.valueOf(value));
  }
}
