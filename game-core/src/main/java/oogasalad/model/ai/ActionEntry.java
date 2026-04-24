package oogasalad.model.ai;

import java.util.Objects;
import java.util.OptionalInt;

/**
 * Immutable log entry for a single action taken during a hand.
 * Game-agnostic — works for poker, UNO, or any turn-based card game.
 *
 * @param playerId       the seat/player who acted
 * @param action         the action name string (e.g. "call", "fold", "raise")
 * @param amount         optional chip amount (bet/raise/call size), empty for non-monetary actions
 * @param phase          the game phase when the action occurred (e.g. "preFlop", "flop")
 * @param sequenceNumber ordering index within the hand (0-based)
 * @author Brian Chen
 */
public record ActionEntry(
    String playerId,
    String action,
    OptionalInt amount,
    String phase,
    int sequenceNumber) {

  public ActionEntry {
    Objects.requireNonNull(playerId, "playerId");
    Objects.requireNonNull(action, "action");
    Objects.requireNonNull(amount, "amount");
    Objects.requireNonNull(phase, "phase");
  }
}
