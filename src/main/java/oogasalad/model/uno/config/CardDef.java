package oogasalad.model.uno.config;

/**
 * How many physical cards of a given archetype belong in the deck.
 *
 * @param type  archetype description
 * @param count copies of this type in the deck
 */
public record CardDef(CardType type, int count) {}
