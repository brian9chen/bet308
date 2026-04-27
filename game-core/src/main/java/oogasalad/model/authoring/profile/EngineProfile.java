package oogasalad.model.authoring.profile;

import java.util.Locale;

/**
 * Identifies the engine "flavor" required to play an authored game.
 * <p>Used by the runtime to select game-type-specific helpers (game contexts, fallback engines,
 * networking entries) without sniffing the game name or filename. Carried in
 * {@link oogasalad.model.authoring.GameMeta}.
 *
 * <p>Adding a new flavor is intentionally explicit: extend the enum, then add the corresponding
 * branches in the registries that consume it. This is the small, expected change-cost in exchange
 * for eliminating the {@code if ("uno".equals(gameName)) ...} branches scattered across the
 * codebase.
 *
 * @author Allen Yao
 * @author Andrew Li
 */
public enum EngineProfile {
  /** Default for authored card games that need no engine-specific hooks (e.g. blackjack, war). */
  GENERIC("generic"),
  /** Texas Hold'em-style hold-and-bet engine flavor. */
  POKER("poker"),
  /** Shedding-style UNO engine flavor. */
  UNO("uno"),
  /** Pokémon-style HP/move card battler engine flavor. */
  POKEMON("pokemon");

  private final String id;

  EngineProfile(String id) {
    this.id = id;
  }

  /** @return the canonical lowercase identifier used in JSON/wire payloads */
  public String id() {
    return id;
  }

  /**
   * @param id case-insensitive id such as "poker" or "uno"; null/blank returns {@link #GENERIC}
   * @return the matching profile, or {@link #GENERIC} when {@code id} is unknown
   */
  public static EngineProfile fromId(String id) {
    if (id == null || id.isBlank()) {
      return GENERIC;
    }
    String normalized = id.trim().toLowerCase(Locale.ROOT);
    for (EngineProfile p : values()) {
      if (p.id.equals(normalized)) {
        return p;
      }
    }
    return GENERIC;
  }
}
