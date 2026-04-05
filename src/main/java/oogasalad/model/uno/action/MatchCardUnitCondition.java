package oogasalad.model.uno.action;

/**
 * Atomic match criteria used inside {@link oogasalad.model.uno.config.MatchCardCondition}.
 */
public enum MatchCardUnitCondition {
  SAME_COLOR,
  SAME_RANK,
  SAME_EFFECT,
  SAME_RANK_PARITY,
  IS_WILD
}
