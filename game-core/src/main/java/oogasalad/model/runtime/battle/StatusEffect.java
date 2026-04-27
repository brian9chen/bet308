package oogasalad.model.runtime.battle;

import java.util.Locale;
import java.util.Optional;

/**
 * Persistent status effect that can be attached to a {@link BattleCardState}. Each value is paired
 * with a canonical lowercase id used in authored JSON.
 *
 * @author Michael Lei
 */
public enum StatusEffect {
  POISON("poison"),
  BURN("burn"),
  PARALYZE("paralyze");

  private final String id;

  StatusEffect(String id) {
    this.id = id;
  }

  /** @return the lowercase id used in JSON parameters and expression arguments */
  public String id() {
    return id;
  }

  /**
   * Resolves a status by case-insensitive id.
   *
   * @param raw id to resolve, may be null/blank
   * @return matching status, or empty when unknown
   */
  public static Optional<StatusEffect> fromId(String raw) {
    if (raw == null || raw.isBlank()) {
      return Optional.empty();
    }
    String n = raw.trim().toLowerCase(Locale.ROOT);
    for (StatusEffect s : values()) {
      if (s.id.equals(n) || s.name().equalsIgnoreCase(n)) {
        return Optional.of(s);
      }
    }
    return Optional.empty();
  }
}
