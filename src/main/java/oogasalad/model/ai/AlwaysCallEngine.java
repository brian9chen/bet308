package oogasalad.model.ai;

import java.util.List;
import java.util.Objects;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;

/**
 * Hardcoded fallback AI: always CALLs if possible, CHECKs if there's nothing to call,
 * otherwise picks the first legal action. Used as the default until a real LLM API key
 * is configured.
 *
 * @author Brian Chen
 */
public class AlwaysCallEngine implements AIDecisionEngine {

  @Override
  public GameAction decideAction(
      GameContext context, HandActionLog actionLog, List<ActionType> legalActions) {
    Objects.requireNonNull(context, "context");
    Objects.requireNonNull(legalActions, "legalActions");
    if (legalActions.isEmpty()) {
      throw new IllegalArgumentException("No legal actions available");
    }
    String playerId = context.activePlayerId();
    ActionType chosen = pickAction(legalActions);
    return GameAction.of(chosen, playerId);
  }

  private ActionType pickAction(List<ActionType> legalActions) {
    if (legalActions.contains(ActionType.CALL)) {
      return ActionType.CALL;
    }
    if (legalActions.contains(ActionType.CHECK)) {
      return ActionType.CHECK;
    }
    return legalActions.get(0);
  }
}
