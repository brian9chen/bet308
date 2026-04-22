package oogasalad.server.multiplayer;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameParameter;

/**
 * Applies host-supplied rule overrides onto a loaded {@link GameDefinition} by replacing matching
 * {@code params} default values.
 *
 * @author Brian Chen
 */
public final class GameDefinitionParamOverrides {

  private GameDefinitionParamOverrides() {}

  /**
   * Returns a copy of {@code def} whose {@link GameDefinition#params()} defaults are replaced for
   * every key in {@code overrides} that already exists in the definition. Unknown keys are
   * ignored.
   *
   * @param def base definition from JSON
   * @param overrides map from POST /rooms {@code params}; values usually {@link Number} or
   *     {@link Boolean}
   */
  public static GameDefinition withParamDefaults(
      GameDefinition def, Map<String, Object> overrides) {
    Objects.requireNonNull(def, "def");
    if (overrides == null || overrides.isEmpty()) {
      return def;
    }
    Map<String, GameParameter> base = def.params();
    Map<String, GameParameter> merged =
        base == null ? new LinkedHashMap<>() : new LinkedHashMap<>(base);
    for (Map.Entry<String, Object> e : overrides.entrySet()) {
      GameParameter gp = merged.get(e.getKey());
      if (gp != null) {
        merged.put(e.getKey(), new GameParameter(gp.type(), coerce(gp.type(), e.getValue())));
      }
    }
    return new GameDefinition(
        def.cardTypes(),
        def.decks(),
        def.zones(),
        def.players(),
        def.playerTemplate(),
        merged,
        def.phaseOrder(),
        def.phases(),
        def.cardEffects(),
        def.turnStructure(),
        def.aiStrategy(),
        def.procedures(),
        def.meta(),
        def.pools(),
        def.deckSource(),
        def.rankValues(),
        def.authoringZoneLayout());
  }

  private static Object coerce(String paramType, Object value) {
    if (value == null || paramType == null) {
      return value;
    }
    if ("number".equalsIgnoreCase(paramType) && value instanceof Number n) {
      double d = n.doubleValue();
      if (d == Math.rint(d) && d >= Integer.MIN_VALUE && d <= Integer.MAX_VALUE) {
        return (int) d;
      }
      return n;
    }
    return value;
  }
}
