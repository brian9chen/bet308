package oogasalad.model.constants;

/**
 * Scoring and tier constants for 5-card poker hand evaluation. Used by
 * {@link oogasalad.model.interpreter.ExpressionEvaluator} to encode hands as a single int (higher
 * is better) and to signal "insufficient community cards" to AI.
 *
 * <p>Encoding: {@link #HAND_CATEGORY_MULTIPLIER} * tier + kicker values scaled by
 * {@link #KICKER_MULTIPLIER} and {@link #KICKER_SCALE_DIVISOR}.
 *
 * @author Brian Chen
 */
public final class PokerHandEncoding {

  /** Cards in a single evaluated poker hand. */
  public static final int POKER_HAND_SIZE = 5;
  /**
   * Multiplier for the hand category tier (0 = high card … 9 = royal/straight flush top tier) in
   * {@code evaluatePokerHand} / {@code scoreHand}.
   */
  public static final int HAND_CATEGORY_MULTIPLIER = 100_000_000;
  /**
   * Default fold threshold in AI: treat any made hand as above this (i.e. one full category
   * increment).
   */
  public static final int DEFAULT_POKER_FOLD_THRESHOLD = HAND_CATEGORY_MULTIPLIER;
  /** Base weight for the first kicker group when constructing the int score. */
  public static final int KICKER_MULTIPLIER = 1_000_000;
  /** Each subsequent kicker group is scaled down by this factor. */
  public static final int KICKER_SCALE_DIVISOR = 100;

  /**
   * Returned by {@code bestPokerHand} when fewer than five total cards are available (e.g. pre-
   * flop); interpreted by AI as "do not fold yet."
   */
  public static final int PRE_FLOP_SENTINEL = 200_000_000;

  /** Ace rank value for non-low straights. */
  public static final int ACE_VALUE = 14;
  /** Ranks in an ace-low straight (A-2-3-4-5). */
  public static final int ACE_LOW_STRAIGHT_HIGH = 5;
  public static final int ACE_LOW_STRAIGHT_NEXT = 4;
  public static final int ACE_LOW_STRAIGHT_MID = 3;
  public static final int ACE_LOW_STRAIGHT_LOW = 2;

  public static final int TIER_HIGH_CARD = 0;
  public static final int TIER_ONE_PAIR = 1;
  public static final int TIER_TWO_PAIR = 2;
  public static final int TIER_THREE_KIND = 3;
  public static final int TIER_STRAIGHT = 4;
  public static final int TIER_FLUSH = 5;
  public static final int TIER_FULL_HOUSE = 6;
  public static final int TIER_FOUR_KIND = 7;
  public static final int TIER_STRAIGHT_FLUSH = 8;
  /** Straight flush with ace high (broadway), including royal. */
  public static final int TIER_STRAIGHT_FLUSH_ACE_HIGH = 9;

  private PokerHandEncoding() {
  }
}
