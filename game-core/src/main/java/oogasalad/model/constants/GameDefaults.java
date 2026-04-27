package oogasalad.model.constants;

import java.util.List;

/**
 * Default numeric values for game rules and authoring UI when JSON or engine params do not specify
 * an override.
 *
 * @author Brian Chen
 */
public final class GameDefaults {

  /** Blackjack / similar: default bust threshold. */
  public static final int DEFAULT_BUST_THRESHOLD = 21;
  /** Dealer or AI: default stand threshold. */
  public static final int DEFAULT_STAND_THRESHOLD = 17;
  /** No-limit / table: default minimum bet. */
  public static final int DEFAULT_MIN_BET = 10;
  /**
   * Sample max-bet in the "Blackjack defaults" authoring template (in-game currency units).
   */
  public static final int DEFAULT_BLACKJACK_TEMPLATE_MAX_BET = 500;
  /**
   * When a card rank in JSON has no value list and is not parseable as an integer, use this as the
   * sole rank value.
   */
  public static final int DEFAULT_SINGLE_RANK_NUMERIC_VALUE = 10;
  /** Poker: default small blind. */
  public static final int DEFAULT_SMALL_BLIND = 10;
  /** Poker: default big blind. */
  public static final int DEFAULT_BIG_BLIND = 20;
  /** Default max seats / lobby size when a game file omits {@code maxPlayers}. */
  public static final int DEFAULT_MAX_PLAYERS = 8;
  /** Smallest number of human or AI players for a room (pairwise play). */
  public static final int MIN_PLAYERS = 2;
  /** A standard 52-card deck. */
  public static final int STANDARD_DECK_SIZE = 52;
  /**
   * Default starting bankroll in authoring and new player definitions.
   */
  public static final int DEFAULT_STARTING_BALANCE = 1000;
  /** Default chip tray denominations (largest to smallest) for bet assembly UIs. */
  public static final List<Integer> DEFAULT_CHIP_DENOMINATIONS = List.of(100, 50, 10, 1);

  private GameDefaults() {
  }
}
