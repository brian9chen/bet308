package oogasalad.model.rules;

/**
 * Player or table initiated actions. Each rules implementation documents which values apply.
 *
 * @author Michael Lei
 */
public enum ActionType {
  PLACE_BET,
  DEAL,
  HIT,
  STAND,
  DOUBLE_DOWN,
  /** Discard and draw for poker or draw games. */
  DISCARD_DRAW,
  /** Play a card from hand to discard pile. */
  PLAY_CARD,
  /** Draw from stock. */
  DRAW_CARD,
  /** Signal one card left when house rules require it. */
  CALL_UNO,
  NEW_ROUND,

  // For Poker
  FOLD,
  CALL,
  RAISE,
  CHECK
}
