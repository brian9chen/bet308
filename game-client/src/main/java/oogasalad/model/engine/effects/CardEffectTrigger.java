package oogasalad.model.engine.effects;

import java.util.Locale;
import java.util.Optional;

/**
 * The lifecycle moments at which a card effect can be fired.
 *
 * <p>Each constant carries a {@link #jsonName()} that matches the {@code "trigger"} string used in
 * the {@code cardEffects} block of authored game JSON, so the loader/writer round-trip is stable
 * regardless of the enum's Java name.
 *
 * <p>This enum is intentionally minimal in Phase A. New trigger points (e.g. {@code onTurnStart},
 * {@code onTurnEnd}) can be added later without touching effect handlers — handlers declare the
 * subset of triggers they support via {@link CardEffectTypeDescriptor#supportedTriggers()}.
 */
public enum CardEffectTrigger {
  /** Fires immediately after a card has been moved into a play/discard zone via a play action. */
  ON_PLAY("onPlay"),
  /** Fires immediately after a card has been drawn into a player-owned zone. */
  ON_DRAW("onDraw"),
  /** Fires immediately after a card has been moved into a designated discard zone. */
  ON_DISCARD("onDiscard");

  private final String jsonName;

  CardEffectTrigger(String jsonName) {
    this.jsonName = jsonName;
  }

  /** The string used in JSON for this trigger (e.g. {@code "onPlay"}). */
  public String jsonName() {
    return jsonName;
  }

  /**
   * Looks up a trigger by its JSON name (case-insensitive).
   *
   * @param name JSON identifier such as {@code "onPlay"}; null or unknown returns empty
   * @return the matching trigger, or {@link Optional#empty()} when not recognized
   */
  public static Optional<CardEffectTrigger> fromJsonName(String name) {
    if (name == null) {
      return Optional.empty();
    }
    String normalized = name.trim().toLowerCase(Locale.ROOT);
    for (CardEffectTrigger t : values()) {
      if (t.jsonName.toLowerCase(Locale.ROOT).equals(normalized)) {
        return Optional.of(t);
      }
    }
    return Optional.empty();
  }
}
