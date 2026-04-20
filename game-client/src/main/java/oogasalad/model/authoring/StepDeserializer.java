package oogasalad.model.authoring;

import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gson deserializer for the {@link Step} sealed hierarchy. Dispatches on the {@code "type"} field
 * to create the appropriate record implementation.
 *
 * @author Michael Lei
 */
public class StepDeserializer implements JsonDeserializer<Step> {

  @Override
  public Step deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context)
      throws JsonParseException {
    JsonObject obj = json.getAsJsonObject();
    String type = obj.get("type").getAsString();
    return switch (type) {
      case "forEach" -> deserializeForEach(obj, context);
      case "if" -> deserializeIf(obj, context);
      case "while" -> deserializeWhile(obj, context);
      case "action" -> deserializeAction(obj);
      case "call" -> deserializeCall(obj);
      default -> throw new JsonParseException("Unknown step type: " + type);
    };
  }

  private Step.ForEach deserializeForEach(JsonObject obj, JsonDeserializationContext ctx) {
    String target = obj.get("target").getAsString();
    String variable = obj.has("variable") ? obj.get("variable").getAsString() : "item";
    String where = obj.has("where") ? obj.get("where").getAsString() : null;
    List<Step> steps = deserializeSteps(obj.getAsJsonArray("steps"), ctx);
    return new Step.ForEach(target, variable, where, steps);
  }

  private Step.If deserializeIf(JsonObject obj, JsonDeserializationContext ctx) {
    String condition = obj.get("condition").getAsString();
    List<Step> thenSteps = deserializeSteps(obj.getAsJsonArray("then"), ctx);
    List<Step> elseSteps =
        obj.has("else") ? deserializeSteps(obj.getAsJsonArray("else"), ctx) : List.of();
    return new Step.If(condition, thenSteps, elseSteps);
  }

  private Step.While deserializeWhile(JsonObject obj, JsonDeserializationContext ctx) {
    String condition = obj.get("condition").getAsString();
    List<Step> steps = deserializeSteps(obj.getAsJsonArray("steps"), ctx);
    return new Step.While(condition, steps);
  }

  private Step.Action deserializeAction(JsonObject obj) {
    String action = obj.get("action").getAsString();
    Map<String, Object> params = new LinkedHashMap<>();
    for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
      String key = entry.getKey();
      if (!"type".equals(key) && !"action".equals(key)) {
        params.put(key, toJavaObject(entry.getValue()));
      }
    }
    return new Step.Action(action, params);
  }

  @SuppressWarnings("unchecked")
  private Step.Call deserializeCall(JsonObject obj) {
    String procedure = obj.get("procedure").getAsString();
    Map<String, Object> args = new LinkedHashMap<>();
    if (obj.has("args") && obj.get("args").isJsonObject()) {
      Map<String, Object> raw = (Map<String, Object>) toJavaObject(obj.get("args"));
      if (raw != null) {
        args.putAll(raw);
      }
    }
    return new Step.Call(procedure, args);
  }

  private List<Step> deserializeSteps(JsonArray array, JsonDeserializationContext ctx) {
    List<Step> steps = new ArrayList<>();
    if (array != null) {
      for (JsonElement element : array) {
        steps.add(ctx.deserialize(element, Step.class));
      }
    }
    return steps;
  }

  private Object toJavaObject(JsonElement element) {
    if (element == null || element.isJsonNull()) {
      return null;
    }
    if (element.isJsonPrimitive()) {
      JsonPrimitive p = element.getAsJsonPrimitive();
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
