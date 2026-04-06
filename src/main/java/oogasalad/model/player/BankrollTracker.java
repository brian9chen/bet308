package oogasalad.model.player;

/**
 * Global chip bankroll shared across all games (blackjack, poker, etc.). The same pool of chips
 * is used everywhere -- winning at blackjack grows the bankroll, buying into poker deducts from it.
 * Starts at the same default as the blackjack starting balance (1000). Resets on app restart.
 *
 * @author Brian Chen
 */
public final class BankrollTracker {

  private static final int DEFAULT_STARTING_CHIPS = 1000;
  private static final BankrollTracker INSTANCE = new BankrollTracker(DEFAULT_STARTING_CHIPS);

  private int bankroll;

  private BankrollTracker(int initialBankroll) {
    this.bankroll = initialBankroll;
  }

  public static BankrollTracker getInstance() {
    return INSTANCE;
  }

  public synchronized int getBankroll() {
    return bankroll;
  }

  /**
   * Sets the bankroll to an exact value. Used when a blackjack session ends to sync the
   * global balance with whatever the player finished with.
   *
   * @param amount new bankroll value (non-negative)
   */
  public synchronized void setBankroll(int amount) {
    if (amount < 0) {
      throw new IllegalArgumentException("Bankroll cannot be negative");
    }
    bankroll = amount;
  }

  /**
   * Deducts the buy-in from the bankroll when a game session starts.
   *
   * @param amount chips to deduct
   * @throws IllegalArgumentException if amount is negative or exceeds bankroll
   */
  public synchronized void deduct(int amount) {
    if (amount < 0) {
      throw new IllegalArgumentException("Cannot deduct negative amount");
    }
    if (amount > bankroll) {
      throw new IllegalArgumentException("Insufficient bankroll");
    }
    bankroll -= amount;
  }

  /**
   * Deposits chips back into the bankroll (e.g. when a poker session ends with winnings).
   *
   * @param amount chips to deposit
   */
  public synchronized void deposit(int amount) {
    if (amount < 0) {
      throw new IllegalArgumentException("Cannot deposit negative amount");
    }
    bankroll += amount;
  }
}
