package oogasalad.model.config;

import java.util.Objects;
import oogasalad.model.rules.blackjack.BlackjackHandEvaluator;
import oogasalad.model.rules.composable.WinCondition;
import oogasalad.model.rules.composable.components.DealerTotalComparisonWinCondition;
import oogasalad.model.rules.composable.components.EmptyHandWinCondition;
import oogasalad.model.rules.composable.components.NoOpWinCondition;
import oogasalad.util.JSONLoader;

/**
 * Win condition component ids and resolver.
 */
public final class WinConditionComponents {

  public static final String DEALER_TOTAL_COMPARISON = "dealer-total-comparison";
  public static final String HAND_RANKING = "hand-ranking";
  public static final String EMPTY_HAND = "empty-hand";

  private WinConditionComponents() {}

  public static WinCondition resolve(
      String winConditionComponent, GameConfig config, JSONLoader loader) {
    Objects.requireNonNull(winConditionComponent, "winConditionComponent");
    Objects.requireNonNull(config, "config");
    Objects.requireNonNull(loader, "loader");
    return switch (winConditionComponent) {
      case DEALER_TOTAL_COMPARISON -> dealerComparisonWinCondition(config, loader);
      case HAND_RANKING -> new NoOpWinCondition();
      case EMPTY_HAND -> new EmptyHandWinCondition();
      default -> throw new IllegalArgumentException("Unknown win condition component: " + winConditionComponent);
    };
  }

  private static WinCondition dealerComparisonWinCondition(GameConfig config, JSONLoader loader) {
    BlackjackRuleConfig ruleConfig = BlackjackRuleConfigMapper.fromGameConfig(config, loader);
    BlackjackHandEvaluator evaluator =
        new BlackjackHandEvaluator(
            ruleConfig.bustThreshold(), ruleConfig.handTotalRules(), ruleConfig.naturalHandCardCount());
    return new DealerTotalComparisonWinCondition(evaluator);
  }
}

