package oogasalad.model.config;

import oogasalad.model.rules.blackjack.BlackjackPayoutPolicy;

/**
 * Settlement credits from {@link GameConfig.Blackjack#payoutRatios()}: naturals, win vs busted
 * dealer, comparison wins, push.
 *
 * @author Larry
 */
public final class ConfiguredBlackjackPayoutPolicy implements BlackjackPayoutPolicy {

  private final double winMult;
  private final double blackjackMult;

  public ConfiguredBlackjackPayoutPolicy(GameConfig.PayoutRatios ratios) {
    this.winMult = GameConfig.ratioToDouble(ratios != null ? ratios.win() : null);
    this.blackjackMult = GameConfig.ratioToDouble(ratios != null ? ratios.blackjack() : null);
  }

  @Override
  public int creditAfterSettlement(SettlementContext ctx) {
    int bet = ctx.betChips();
    if (bet <= 0) {
      return 0;
    }

    if (ctx.playerBust()) {
      return 0;
    }
    if (ctx.dealerNatural()) {
      return ctx.playerNatural() ? bet : 0;
    }
    if (ctx.playerNatural()) {
      return bet + (int) Math.round(bet * blackjackMult);
    }

    boolean dealerBust = ctx.dealerTotal() > ctx.bustThreshold();
    if (dealerBust) {
      return bet + (int) Math.round(bet * winMult);
    }

    if (ctx.playerTotal() > ctx.dealerTotal()) {
      return bet + (int) Math.round(bet * winMult);
    }
    if (ctx.playerTotal() == ctx.dealerTotal()) {
      return bet;
    }
    return 0;
  }
}
