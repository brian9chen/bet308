package oogasalad.model.runtime.battle;

import java.util.Locale;
import java.util.Map;

/**
 * Five-type rock-paper-scissors effectiveness chart used by Pokémon-flavored authored games.
 * Intentionally tiny (5 types instead of the canonical 18) to keep the rules surface manageable.
 *
 * <p>Rows are attacking move type, columns are defender type. {@code 2.0} = super-effective,
 * {@code 0.5} = not very effective, {@code 1.0} = neutral. Unknown types resolve to neutral.
 *
 * @author Michael Lei
 */
public final class TypeEffectiveness {

  public static final String FIRE = "fire";
  public static final String WATER = "water";
  public static final String GRASS = "grass";
  public static final String ELECTRIC = "electric";
  public static final String NORMAL = "normal";

  private static final Map<String, Map<String, Double>> CHART = Map.of(
      FIRE, Map.of(GRASS, 2.0, WATER, 0.5, FIRE, 0.5),
      WATER, Map.of(FIRE, 2.0, GRASS, 0.5, WATER, 0.5),
      GRASS, Map.of(WATER, 2.0, FIRE, 0.5, GRASS, 0.5),
      ELECTRIC, Map.of(WATER, 2.0, GRASS, 0.5, ELECTRIC, 0.5),
      NORMAL, Map.of());

  private TypeEffectiveness() {}

  /**
   * Returns the multiplier for {@code attackingType} striking a defender with {@code defenderType}.
   *
   * @param attackingType move type id
   * @param defenderType defender card type id
   * @return multiplier (defaults to 1.0 when either type is null/blank/unknown)
   */
  public static double multiplier(String attackingType, String defenderType) {
    String a = normalize(attackingType);
    String d = normalize(defenderType);
    if (a == null || d == null) {
      return 1.0;
    }
    Map<String, Double> row = CHART.get(a);
    if (row == null) {
      return 1.0;
    }
    return row.getOrDefault(d, 1.0);
  }

  /** Same-type-attack-bonus: 1.5x when the attacker shares the move's type. */
  public static double stab(String attackingType, String attackerType) {
    String a = normalize(attackingType);
    String at = normalize(attackerType);
    return a != null && at != null && a.equals(at) ? 1.5 : 1.0;
  }

  private static String normalize(String s) {
    if (s == null || s.isBlank()) {
      return null;
    }
    return s.trim().toLowerCase(Locale.ROOT);
  }
}
