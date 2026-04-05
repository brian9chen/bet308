package oogasalad.model.uno.config;

/**
 * Declarative action rule, e.g. {@code PLAY_CARD} with match conditions.
 *
 * @param id    stable action id such as {@code PLAY_CARD}
 * @param match when the action's card matches the table top
 */
public record ActionDef(String id, MatchCardCondition match) {}
