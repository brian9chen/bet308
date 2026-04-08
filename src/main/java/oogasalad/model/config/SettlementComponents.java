package oogasalad.model.config;

import java.util.Objects;
import oogasalad.model.rules.composable.SettlementPolicy;
import oogasalad.model.rules.composable.components.BlackjackPayoutSettlementPolicy;
import oogasalad.model.rules.composable.components.NoOpSettlementPolicy;
import oogasalad.model.rules.composable.components.ZeroSumWinnerSettlementPolicy;
import oogasalad.util.JSONLoader;

/**
 * Settlement component ids and resolver.
 */
public final class SettlementComponents {

  public static final String BLACKJACK_PAYOUT = "blackjack-payout";
  public static final String POKER_POT_SETTLEMENT = "poker-pot-settlement";
  public static final String ZERO_SUM_SCORE = "zero-sum-score";

  private SettlementComponents() {}

  public static SettlementPolicy resolve(
      String settlementComponent, GameConfig config, JSONLoader loader) {
    Objects.requireNonNull(settlementComponent, "settlementComponent");
    Objects.requireNonNull(config, "config");
    Objects.requireNonNull(loader, "loader");
    return switch (settlementComponent) {
      case BLACKJACK_PAYOUT -> blackjackPayoutPolicy(config, loader);
      case POKER_POT_SETTLEMENT -> new NoOpSettlementPolicy();
      case ZERO_SUM_SCORE -> new ZeroSumWinnerSettlementPolicy();
      default -> throw new IllegalArgumentException("Unknown settlement component: " + settlementComponent);
    };
  }

  private static SettlementPolicy blackjackPayoutPolicy(GameConfig config, JSONLoader loader) {
    BlackjackRuleConfig ruleConfig = BlackjackRuleConfigMapper.fromGameConfig(config, loader);
    return new BlackjackPayoutSettlementPolicy(ruleConfig.payoutPolicy());
  }
}

