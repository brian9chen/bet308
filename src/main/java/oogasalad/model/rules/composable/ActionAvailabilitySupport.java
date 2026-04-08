package oogasalad.model.rules.composable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.ValidationResult;

/**
 * Shared helper for candidate-actions-by-phase plus validate-probe filtering.
 *
 * @author Allen Yao
 */
public final class ActionAvailabilitySupport {

  private ActionAvailabilitySupport() {}

  public static List<ActionType> legalForPlayer(
      String playerId,
      GameTable state,
      Function<GamePhase, List<ActionType>> candidatesForPhase,
      ValidationFunction validationFunction) {
    Objects.requireNonNull(playerId, "playerId");
    Objects.requireNonNull(state, "state");
    Objects.requireNonNull(candidatesForPhase, "candidatesForPhase");
    Objects.requireNonNull(validationFunction, "validationFunction");
    List<ActionType> candidates = candidatesForPhase.apply(state.phase());
    List<ActionType> legal = new ArrayList<>();
    for (ActionType type : candidates) {
      GameAction probe = GameAction.of(type, playerId);
      if (validationFunction.validate(probe, state).valid()) {
        legal.add(type);
      }
    }
    return List.copyOf(legal);
  }

  @FunctionalInterface
  public interface ValidationFunction {
    ValidationResult validate(GameAction action, GameTable state);
  }
}
