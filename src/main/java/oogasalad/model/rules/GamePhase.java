package oogasalad.model.rules;

/**
 * Coarse phase for a table session. Rules read and update this through GameTable.
 *
 * @author Michael Lei
 */
public enum GamePhase {
  SETUP,
  BETTING,
  PLAYING,
  DEALER,
  RESOLUTION,
  ROUND_COMPLETE,

  // Poker phases
  PRE_FLOP,
  FLOP,
  TURN,
  RIVER,
  SHOWDOWN
}
