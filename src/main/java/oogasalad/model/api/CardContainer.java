package oogasalad.model.api;

import oogasalad.model.data.Card;

/**
 * High-level abstraction for an ordered collection of cards natively held by a player.
 * Protects representation of internal hand manipulation.
 *
 * @author Michael Setji
 */
public interface CardContainer extends Iterable<Card> {

    /**
     * Appends a card to the end of the container.
     *
     * @param card the object to append.
     */
    void addCard(Card card);

    /**
     * Determines the number of elements held.
     *
     * @return count of cards in the container.
     */
    int size();

    /**
     * Evaluates if any elements exist.
     *
     * @return truth flag if empty.
     */
    boolean isEmpty();

    /**
     * Discards all tracked instances.
     */
    void clear();
}
