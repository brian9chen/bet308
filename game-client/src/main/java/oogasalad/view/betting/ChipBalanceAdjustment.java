package oogasalad.view.betting;

/**
 * Pure helpers for demo chip wallet math (no payment processing).
 */
public final class ChipBalanceAdjustment {

  public static final long MAX_PLAY_MONEY_CHIPS = 9_999_999_999L;

  private ChipBalanceAdjustment() {
  }

  public static long clampBalanceToPlayMoneyRange(long balance) {
    if (balance < 0L) {
      return 0L;
    }
    return Math.min(balance, MAX_PLAY_MONEY_CHIPS);
  }

  public static long newBalanceAfterDelta(long currentBalance, long deltaChips) {
    return clampBalanceToPlayMoneyRange(currentBalance + deltaChips);
  }
}
