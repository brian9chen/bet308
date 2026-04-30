package oogasalad.model.authoring.profile;

import java.util.Locale;

/**
 * Identifies which AI personality / prompt builder applies to an authored game.
 * <p>Used by {@code AIPlayerHandler} and {@code EngineAdviceCoordinator} to select the right
 * {@code GameContext} factory, fallback engine, and LLM prompt builder without inspecting the
 * game name. Carried in {@link oogasalad.model.authoring.GameMeta}.
 *
 * @author Allen Yao
 * @author Andrew Li
 */
public enum AiProfile {
  /** No AI strategy registered for this game (decisions handled elsewhere or not at all). */
  NONE("none"),
  /** Texas Hold'em-style betting AI (calls/raises/folds) and LLM prompt builder. */
  POKER("poker"),
  /** Ace-to-five lowball draw AI and prompt builders. */
  ACE_TO_FIVE_LOWBALL("ace_to_five_lowball"),
  /** UNO-style shedding AI (play matching card or draw) and LLM prompt builder. */
  UNO("uno");

  private final String id;

  AiProfile(String id) {
    this.id = id;
  }

  /** @return the canonical lowercase identifier used in JSON/wire payloads */
  public String id() {
    return id;
  }

  /**
   * @param id case-insensitive id such as "poker", "uno", or "none"
   * @return the matching profile, or {@link #NONE} when {@code id} is null/blank/unknown
   */
  public static AiProfile fromId(String id) {
    if (id == null || id.isBlank()) {
      return NONE;
    }
    String normalized = id.trim().toLowerCase(Locale.ROOT);
    for (AiProfile p : values()) {
      if (p.id.equals(normalized)) {
        return p;
      }
    }
    return NONE;
  }
}
