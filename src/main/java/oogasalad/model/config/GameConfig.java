package oogasalad.model.config;

import java.util.List;
import java.util.Map;

/**
 * For deserialized game JSON.
 *
 * @author Ashley Ruan
 */
public record GameConfig(String gameType, String gameId, Blackjack blackjack) {

  public record Blackjack(
      String deckSource,
      int numberOfDecks,
      int tableMinBet,
      int tableMaxBet,
      String dealerStandsOn,
      PayoutRatios payoutRatios,
      Map<String, List<Integer>> rankValues,
      int bustThreshold,
      int naturalHandCardCount,
      int initialDealPasses,
      int doubleDownHandSize,
      int doubleDownStakeMultiplier) {}

  public record PayoutRatios(Ratio win, Ratio blackjack) {}

  public record Ratio(int numerator, int denominator) {}
}
