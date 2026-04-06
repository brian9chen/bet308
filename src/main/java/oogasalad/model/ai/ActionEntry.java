package oogasalad.model.ai;

import java.util.Objects;
import java.util.OptionalInt;
import oogasalad.model.rules.ActionType;

/**
 * Immutable log entry for a single action taken during a hand.
 * Game-agnostic — works for poker, UNO, or any turn-based card game.
 *
 * @param playerId  the seat/player who acted
 * @param action    the type of action taken
 * @param amount    optional chip amount (bet/raise/call size), empty for non-monetary actions
 * @param phase     the game phase when the action occurred (e.g. "PRE_FLOP", "FLOP")
 * @param sequenceNumber ordering index within the hand (0-based)
 * @author Brian Chen
 */
public record ActionEntry(
    String playerId,
    ActionType action,
    OptionalInt amount,
    String phase,
    int sequenceNumber) {

  public ActionEntry {
    Objects.requireNonNull(playerId, "playerId");
    Objects.requireNonNull(action, "action");
    Objects.requireNonNull(amount, "amount");
    Objects.requireNonNull(phase, "phase");
  }

  /**
   * Convenience factory for actions without a chip amount.
   */
  public static ActionEntry of(String playerId, ActionType action, String phase, int seq) {
    return new ActionEntry(playerId, action, OptionalInt.empty(), phase, seq);
  }

  /**
   * Convenience factory for actions with a chip amount.
   */
  public static ActionEntry withAmount(
      String playerId, ActionType action, int amount, String phase, int seq) {
    return new ActionEntry(playerId, action, OptionalInt.of(amount), phase, seq);
  }

  /**
   * Human-readable representation for prompt building.
   */
  public String toLogString() {
    String base = playerId + " " + action.name();
    return amount.isPresent() ? base + " " + amount.getAsInt() : base;
  }
}
