package oogasalad.model.rules.composable;

import java.util.List;
import java.util.Objects;
import java.util.Random;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.ValidationResult;

/**
 * Generic rules implementation assembled from pluggable capabilities.
 *
 * @author Allen Yao
 */
public final class ComposableGameRules implements GameRules {

  private final String gameId;
  private final DealPolicy dealPolicy;
  private final ActionCapability actionCapability;
  private final WinCondition winCondition;
  private final SettlementPolicy settlementPolicy;

  public ComposableGameRules(
      String gameId,
      DealPolicy dealPolicy,
      ActionCapability actionCapability,
      WinCondition winCondition,
      SettlementPolicy settlementPolicy) {
    this.gameId = Objects.requireNonNull(gameId, "gameId");
    this.dealPolicy = Objects.requireNonNull(dealPolicy, "dealPolicy");
    this.actionCapability = Objects.requireNonNull(actionCapability, "actionCapability");
    this.winCondition = Objects.requireNonNull(winCondition, "winCondition");
    this.settlementPolicy = Objects.requireNonNull(settlementPolicy, "settlementPolicy");
  }

  @Override
  public String gameId() {
    return gameId;
  }

  @Override
  public void setupTable(GameTable state, Random random) {
    dealPolicy.setupTable(state, random);
  }

  @Override
  public ValidationResult validateAction(GameAction action, GameTable state) {
    return actionCapability.validateAction(action, state);
  }

  @Override
  public void applyAction(GameAction action, GameTable state) {
    actionCapability.applyAction(action, state);
  }

  @Override
  public void resolveRound(GameTable state) {
    if (state.phase() == GamePhase.ROUND_COMPLETE) {
      return;
    }
    if (state.phase() != GamePhase.RESOLUTION) {
      throw new IllegalStateException("resolveRound requires RESOLUTION, was " + state.phase());
    }
    OutcomeModel outcome = winCondition.evaluate(state);
    settlementPolicy.settle(state, outcome);
    state.setPhase(GamePhase.ROUND_COMPLETE);
  }

  @Override
  public List<ActionType> availableActions(String playerId, GameTable state) {
    return actionCapability.availableActions(playerId, state);
  }

  @Override
  public int minCardsForDeal(GameTable state) {
    return dealPolicy.minCardsForDeal(state);
  }
}
