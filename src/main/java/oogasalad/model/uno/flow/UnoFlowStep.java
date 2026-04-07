package oogasalad.model.uno.flow;

/**
 * High-level UNO turn / setup steps for a future rules state machine.
 */
public enum UnoFlowStep {
  DEAL_CARD,
  ADVANCE_TO_PLAYER,
  CHECK_TAG_EFFECT,
  MUST_PLAY_CARD
}
