package oogasalad.model.authoring;

import java.util.Locale;
import java.util.Map;

/**
 * Defines a card zone — a named container that holds card instances at runtime. Hands, draw piles,
 * discard piles, and community boards are all zones.
 *
 * @param id zone key used in gameflow references
 * @param owner player id that owns this zone, or {@code null} for shared zones
 * @param visibility per-position visibility rules (e.g. {@code {"default": "faceDown"}})
 * @param ordering structural ordering: {@code "stack"}, {@code "list"}, etc.
 * @param perPlayer if true, one instance of this zone is created per non-dealer player at runtime
 *                  with the id pattern {@code <id>_<playerId>}
 * @param effectRole opt-in role for automatic card-effect firing when cards arrive in this zone;
 *                   defaults to {@link EffectRole#NONE NONE}
 * @author Michael Lei
 */
public record ZoneDefinition(
    String id,
    String owner,
    Map<String, String> visibility,
    String ordering,
    boolean perPlayer,
    EffectRole effectRole
) {

  public ZoneDefinition {
    if (effectRole == null) {
      effectRole = EffectRole.NONE;
    }
  }

  /**
   * Backward-compatible constructor for callers that pre-date the {@link EffectRole} field.
   * Defaults {@code effectRole} to {@link EffectRole#NONE NONE} — i.e. no automatic card-effect
   * firing on this zone.
   */
  public ZoneDefinition(
      String id,
      String owner,
      Map<String, String> visibility,
      String ordering,
      boolean perPlayer) {
    this(id, owner, visibility, ordering, perPlayer, EffectRole.NONE);
  }

  /**
   * Declares what (if anything) should happen automatically when a card arrives in this zone.
   *
   * <ul>
   *   <li>{@link #NONE} — no automatic firing. Effects only run when explicitly invoked via the
   *       {@code triggerEffect} action or the {@code triggerCardEffects} turn-action flag.
   *   <li>{@link #HAND} — adding a card fires {@code onDraw} for that card.
   *   <li>{@link #PLAY} — adding a card fires {@code onPlay} for that card. Use this for
   *       designated play zones (e.g. UNO's discard pile, which is also the play area) where the
   *       act of moving a card in <em>is</em> playing it.
   *   <li>{@link #DISCARD} — adding a card fires {@code onDiscard} for that card. Use this for
   *       genuine "throw it away" zones — e.g. an end-of-turn mandatory discard pile in a draw
   *       game — where the card is being removed from play rather than activated.
   * </ul>
   *
   * <p>Kept deliberately small: games that want multiple semantics on the same zone should use
   * the explicit {@code triggerEffect} action rather than combining roles.
   */
  public enum EffectRole {
    NONE,
    HAND,
    PLAY,
    DISCARD;

    /**
     * Parses a JSON string (case-insensitive). {@code null}, blank, or unrecognized values map to
     * {@link #NONE} so older game definitions (and hand-authored JSON) load without errors.
     */
    public static EffectRole fromJson(String value) {
      if (value == null || value.isBlank()) {
        return NONE;
      }
      try {
        return EffectRole.valueOf(value.trim().toUpperCase(Locale.ROOT));
      } catch (IllegalArgumentException e) {
        return NONE;
      }
    }
  }
}
