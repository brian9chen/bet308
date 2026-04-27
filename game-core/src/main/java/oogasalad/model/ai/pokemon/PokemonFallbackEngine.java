package oogasalad.model.ai.pokemon;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.ai.AIDecisionEngine;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;

/**
 * Greedy heuristic engine for Pokémon-style battlers. Picks the highest-expected-damage move,
 * targeting the opponent's active card. Switches only when the AI's active is fainted; chooses
 * the first non-fainted bench card.
 *
 * @author Michael Lei
 */
public final class PokemonFallbackEngine implements AIDecisionEngine {

  @Override
  public AIDecisionResult decideAction(
      GameContext context, HandActionLog actionLog, List<String> legalActions) {
    Objects.requireNonNull(context, "context");
    Objects.requireNonNull(legalActions, "legalActions");
    if (legalActions.isEmpty()) {
      throw new IllegalArgumentException("No legal actions available");
    }
    if (!(context instanceof PokemonGameContext pkm)) {
      return AIDecisionResult.of(legalActions.getFirst());
    }

    boolean activeFainted = pkm.ownActive() == null || pkm.ownActive().fainted();
    if (activeFainted && hasSwitchAction(legalActions)) {
      return chooseSwitch(pkm, legalActions);
    }

    PokemonGameContext.Move best = pkm.pickBestMove();
    if (best != null) {
      String chosen = "useMove" + (best.index() + 1);
      if (legalActions.contains(chosen)) {
        Map<String, Object> data = new LinkedHashMap<>();
        if (pkm.opponentActive() != null) {
          data.put("targetCardId", pkm.opponentActive().instanceId());
        }
        if (pkm.ownActive() != null) {
          data.put("attackerCardId", pkm.ownActive().instanceId());
        }
        return AIDecisionResult.withData(chosen, data);
      }
    }

    if (hasSwitchAction(legalActions)) {
      return chooseSwitch(pkm, legalActions);
    }
    return AIDecisionResult.of(legalActions.getFirst());
  }

  private static boolean hasSwitchAction(List<String> legal) {
    return legal.contains("switch") || legal.contains("forcedSwitch");
  }

  private static AIDecisionResult chooseSwitch(
      PokemonGameContext pkm, List<String> legalActions) {
    String action = legalActions.contains("forcedSwitch") ? "forcedSwitch" : "switch";
    PokemonGameContext.BoardCard target = pkm.firstHealthyBench();
    if (target == null) {
      return AIDecisionResult.of(action);
    }
    return AIDecisionResult.withData(action, Map.of("switchCardId", target.instanceId()));
  }
}
