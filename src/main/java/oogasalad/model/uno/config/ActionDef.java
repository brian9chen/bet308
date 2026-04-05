package oogasalad.model.uno.config;

/**
 * Declarative action rule, e.g. {@code PLAY_CARD} with match conditions.
 *
 * @param id    stable action id such as {@code PLAY_CARD}
 * @param match property-based match expression (see {@link MatchExpressionConfig})
 */
public record ActionDef(String id, MatchExpressionConfig match) {}
