package oogasalad.model.rules.composable;

import java.util.List;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.ValidationResult;

/**
 * Encapsulates action legality, state transitions, and UI action surfacing.
 *
 * @author Allen Yao
 */
public interface ActionCapability {

  ValidationResult validateAction(GameAction action, GameTable state);

  void applyAction(GameAction action, GameTable state);

  default List<ActionType> availableActions(String playerId, GameTable state) {
    return List.of();
  }
}
