package oogasalad.model.rules.blackjack;

/**
 * Computes chip returns for a settled player hand. Authoring supplies the table rules.
 *
 * @author Michael Lei
 */
@FunctionalInterface
public interface BlackjackPayoutPolicy {

  /**
   * Chips to return to the player including original stake on win or push. Stake was already
   * deducted at bet time.
   *
   * @param ctx settlement inputs
   * @return chips to credit
   */
  int creditAfterSettlement(SettlementContext ctx);

  /**
   * Inputs for one player settlement.
   *
   * @param betChips stake
   * @param playerNatural player natural blackjack
   * @param dealerNatural dealer natural blackjack
   * @param playerBust player busted
   * @param playerTotal player best total
   * @param dealerTotal dealer best total
   * @param bustThreshold bust threshold
   * @author Michael Lei
   */
  record SettlementContext(
      int betChips,
      boolean playerNatural,
      boolean dealerNatural,
      boolean playerBust,
      int playerTotal,
      int dealerTotal,
      int bustThreshold) {}
}
