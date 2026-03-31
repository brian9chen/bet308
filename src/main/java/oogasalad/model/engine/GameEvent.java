package oogasalad.model.engine;

import java.util.Objects;
import java.util.Optional;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.ValidationResult;

/**
 * Fine-grained game event payload published by the engine.
 *
 * <p>The class is intentionally generic so additional event types and payload fields can be added
 * without changing observer interfaces.
 *
 * @author Carrie Hang
 */
public final class GameEvent {

  /**
   * Engine event kinds.
   */
  public enum Type {
    TABLE_SETUP_COMPLETED,
    ACTION_RECEIVED,
    ACTION_VALIDATED,
    ACTION_REJECTED,
    ACTION_APPLIED,
    ROUND_RESOLVED,
    AWAITING_NEXT_ACTION
  }

  private final Type type;
  private final Optional<ActionType> actionType;
  private final Optional<String> playerId;
  private final Optional<String> message;
  private final Optional<ValidationResult> validationResult;

  /**
   * Creates a game event.
   *
   * @param type event kind
   * @param actionType optional related action type
   * @param playerId optional actor id
   * @param message optional human-readable message
   * @param validationResult optional validation payload
   */
  public GameEvent(
      Type type,
      Optional<ActionType> actionType,
      Optional<String> playerId,
      Optional<String> message,
      Optional<ValidationResult> validationResult) {
    this.type = Objects.requireNonNull(type, "type");
    this.actionType = Objects.requireNonNull(actionType, "actionType");
    this.playerId = Objects.requireNonNull(playerId, "playerId");
    this.message = Objects.requireNonNull(message, "message");
    this.validationResult = Objects.requireNonNull(validationResult, "validationResult");
  }

  public Type type() {
    return type;
  }

  public Optional<ActionType> actionType() {
    return actionType;
  }

  public Optional<String> playerId() {
    return playerId;
  }

  public Optional<String> message() {
    return message;
  }

  public Optional<ValidationResult> validationResult() {
    return validationResult;
  }

  /**
   * Convenience factory for an event with only kind and message.
   *
   * @param type event kind
   * @param message optional message
   * @return event instance
   */
  public static GameEvent of(Type type, String message) {
    return new GameEvent(
        type, Optional.empty(), Optional.empty(), Optional.ofNullable(message), Optional.empty());
  }
}
