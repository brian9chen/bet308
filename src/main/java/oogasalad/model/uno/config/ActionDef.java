package oogasalad.model.uno.config;

/**
 * Declarative action rule, e.g. {@code PLAY_CARD} with match conditions.
 *
 * @param id     stable action id such as {@code PLAY_CARD}
 * @param match  property-based match expression (see {@link MatchExpressionConfig}); null uses
 *               {@link oogasalad.model.uno.action.MatchCardCondition#classicUno()} at runtime
 * @param effect effect id such as {@code CARD_PLAY}; null defaults per action id
 */
public record ActionDef(String id, MatchExpressionConfig match, String effect) {

  public ActionDef(String id, MatchExpressionConfig match) {
    this(id, match, null);
  }
}
