package oogasalad.model.interpreter;

import java.util.List;

/**
 * Event emitted by the gameflow interpreter during execution. Observers use these to update the UI
 * or log game progress.
 *
 * @param type the kind of event
 * @param detail context string (phase name, action name, player id, etc.)
 * @param playerId relevant player, or null
 * @param allowedActions for AWAITING_ACTION events, the set of legal responses
 * @author Michael Lei
 */
public record InterpreterEvent(
    Type type, String detail, String playerId, List<String> allowedActions) {

  public enum Type {
    PHASE_STARTED,
    PHASE_COMPLETE,
    ACTION_EXECUTED,
    AWAITING_ACTION,
    STATE_CHANGED,
    GAME_OVER
  }

  public InterpreterEvent(Type type, String detail) {
    this(type, detail, null, null);
  }

  public InterpreterEvent(Type type, String detail, String playerId) {
    this(type, detail, playerId, null);
  }
}
