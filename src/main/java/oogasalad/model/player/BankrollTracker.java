package oogasalad.model.player;

/**
 * In-memory bankroll tracker for the human player across poker sessions. Resets on app restart.
 * Thread-safe for JavaFX single-thread usage but synchronized for safety.
 *
 * @author Brian Chen
 */
public final class BankrollTracker {

  private static final int DEFAULT_BANKROLL = 10_000;
  private static final BankrollTracker INSTANCE = new BankrollTracker(DEFAULT_BANKROLL);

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
   * Deposits chips back into the bankroll when a game session ends.
   *
   * @param amount chips to deposit (player's final stack)
   */
  public synchronized void deposit(int amount) {
    if (amount < 0) {
      throw new IllegalArgumentException("Cannot deposit negative amount");
    }
    bankroll += amount;
  }

  /**
   * Resets the bankroll to the default value.
   */
  public synchronized void reset() {
    bankroll = DEFAULT_BANKROLL;
  }
}
