package oogasalad.app.poker;

/**
 * Immutable configuration selected by the player on the poker setup screen before launching a game.
 *
 * @param aiCount      number of AI opponents (1-7)
 * @param smallBlind   small blind chip amount
 * @param bigBlind     big blind chip amount
 * @param startingStack starting chips for every seat (human + AIs)
 * @author Brian Chen
 */
public record PokerGameConfig(int aiCount, int smallBlind, int bigBlind, int startingStack) {

  public static final int MIN_AI = 1;
  public static final int MAX_AI = 7;
  public static final int DEFAULT_AI_COUNT = 3;
  public static final int DEFAULT_SMALL_BLIND = 5;
  public static final int DEFAULT_BIG_BLIND = 10;
  public static final int DEFAULT_STARTING_STACK = 1000;

  public PokerGameConfig {
    if (aiCount < MIN_AI || aiCount > MAX_AI) {
      throw new IllegalArgumentException("AI count must be between " + MIN_AI + " and " + MAX_AI);
    }
    if (smallBlind <= 0) {
      throw new IllegalArgumentException("Small blind must be positive");
    }
    if (bigBlind < smallBlind) {
      throw new IllegalArgumentException("Big blind must be >= small blind");
    }
    if (startingStack < bigBlind) {
      throw new IllegalArgumentException("Starting stack must be >= big blind");
    }
  }
}
