package oogasalad.model.config;

import java.util.List;
import java.util.Map;
import oogasalad.model.uno.config.ActionDef;
import oogasalad.model.uno.config.CardDef;

/**
 * For deserialized game JSON.
 *
 * @author Ashley Ruan
 */
public record GameConfig(
    String gameType, String gameId, Blackjack blackjack, Poker poker, Uno uno, Components components) {

  /** Convenience constructor for configs that only have a blackjack section. */
  public GameConfig(String gameType, String gameId, Blackjack blackjack) {
    this(gameType, gameId, blackjack, null, null, null);
  }

  /** Convenience constructor for configs without explicit component declarations. */
  public GameConfig(String gameType, String gameId, Blackjack blackjack, Poker poker, Uno uno) {
    this(gameType, gameId, blackjack, poker, uno, null);
  }

  /** UNO-specific section in game JSON. */
  public record Uno(
      int minPlayers, int maxPlayers, List<ActionDef> actions, List<CardDef> deck) {

    public Uno {
      actions = actions != null ? List.copyOf(actions) : List.of();
      deck = deck != null ? List.copyOf(deck) : List.of();
    }
  }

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

  public record Poker(
      String deckSource,
      int numberOfDecks,
      int smallBlind,
      int bigBlind,
      int maxPlayers,
      int communityCardCount,
      int holeCardCount) {}

  public record PayoutRatios(Ratio win, Ratio blackjack) {}

  public record Ratio(int numerator, int denominator) {}

  public record Components(
      String bettingComponent,
      String winConditionComponent,
      String flowComponent,
      String dealComponent,
      String actionComponent,
      String settlementComponent) {}

  /**
   * Converts a payout ratio to a multiplier (e.g. 3/2 → 1.5). Used by blackjack settlement.
   *
   * @param r ratio from JSON, or null for default 1.0
   */
  public static double ratioToDouble(Ratio r) {
    if (r == null) {
      return 1.0;
    }
    if (r.denominator() == 0) {
      throw new IllegalArgumentException("payout ratio denominator cannot be 0");
    }
    return ((double) r.numerator()) / r.denominator();
  }
}
