package oogasalad.model.rules;

import java.util.Objects;

/**
 * Per-player outcome after round settlement. The {@code outcomeKey} is an i18n-safe string
 * (e.g. "outcome.win", "outcome.bust") that the view maps to localized display text.
 * {@code netChips} is the signed chip delta relative to the player's bet: positive for profit,
 * zero for push, negative for loss.
 *
 * @param outcomeKey i18n resource key for the outcome label
 * @param netChips   signed chip change (credit minus original bet)
 * @author Brian Chen
 */
public record RoundResult(String outcomeKey, int netChips) {

  public static final String BLACKJACK = "outcome.blackjack";
  public static final String WIN = "outcome.win";
  public static final String PUSH = "outcome.push";
  public static final String LOSE = "outcome.lose";
  public static final String BUST = "outcome.bust";

  // Poker outcomes
  public static final String FOLD = "outcome.fold";
  public static final String POT_WIN = "outcome.potWin";

  public static final String UNO_WIN = "outcome.unoWin";

  public RoundResult {
    Objects.requireNonNull(outcomeKey, "outcomeKey");
  }
}
