package oogasalad.model.data;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import oogasalad.model.api.CardContainer;

/**
 * Ordered mutable collection of cards held by a participant during play. Index 0 is the first slot
 * (for example earliest dealt); the last index is the most recently added card. Rules and views use
 * this order for scoring, legal plays, and fan layout; this class only stores and updates the list.
 *
 * Which player owns a hand is tracked outside this type. Face-up versus face-down visibility is also
 * outside this class unless you use a richer model.
 *
 * @author Brian Chen
 */
public class Hand implements CardContainer {

    private final List<Card> cards;

    /** Creates an empty hand. */
    public Hand() {
        this.cards = new ArrayList<>();
    }

    /**
     * Creates a hand whose order matches the given collection. The collection is copied.
     *
     * @param cardsInOrder cards from first-dealt to most recent
     */
    public Hand(Collection<? extends Card> cardsInOrder) {
        this.cards = new ArrayList<>(Objects.requireNonNull(cardsInOrder, "cardsInOrder"));
    }

    /**
     * @return number of cards in this hand
     */
    public int size() {
        return cards.size();
    }

    /**
     * @return true if there are no cards
     */
    public boolean isEmpty() {
        return cards.isEmpty();
    }

    /**
     * Discards all cards.
     */
    public void clear() {
        cards.clear();
    }

    /**
     * Appends a card to the end of the hand (typical for a newly dealt card).
     *
     * @param card must not be null
     * @throws NullPointerException if card is null
     */
    public void addCard(Card card) {
        cards.add(Objects.requireNonNull(card, "card"));
    }

    /**
     * Inserts a card at the given index; cards at or after that index shift up.
     *
     * @param index insertion index from 0 through size() inclusive
     * @param card must not be null
     * @throws NullPointerException if card is null
     * @throws IndexOutOfBoundsException if index is out of range
     */
    public void addCard(int index, Card card) {
        cards.add(index, Objects.requireNonNull(card, "card"));
    }

    /**
     * Appends every card in iteration order.
     *
     * @param toAdd must not be null; no element may be null
     * @throws NullPointerException if toAdd or any element is null
     */
    public void addAll(Collection<? extends Card> toAdd) {
        Objects.requireNonNull(toAdd, "toAdd");
        for (Card c : toAdd) {
            cards.add(Objects.requireNonNull(c, "card in toAdd"));
        }
    }

    /**
     * @param index position from 0 through size() exclusive
     * @return the card at that position
     * @throws IndexOutOfBoundsException if index is out of range
     */
    public Card getCard(int index) {
        return cards.get(index);
    }

    /**
     * Removes the first occurrence of the given card in this hand, if present.
     *
     * @param card card to remove; must not be null
     * @return true if a matching card was removed (Card.equals)
     * @throws NullPointerException if card is null
     */
    public boolean removeCard(Card card) {
        return cards.remove(Objects.requireNonNull(card, "card"));
    }

    /**
     * Removes and returns the card at the given index.
     *
     * @param index position from 0 through size() exclusive
     * @return the removed card
     * @throws IndexOutOfBoundsException if index is out of range
     */
    public Card removeCardAt(int index) {
        return cards.remove(index);
    }

    /**
     * @param card candidate; must not be null
     * @return true if this hand contains the card (Card.equals)
     * @throws NullPointerException if card is null
     */
    public boolean contains(Card card) {
        return cards.contains(Objects.requireNonNull(card, "card"));
    }

    /**
     * @param card must not be null
     * @return index of the first matching card, or -1 if none
     * @throws NullPointerException if card is null
     */
    public int indexOf(Card card) {
        return cards.indexOf(Objects.requireNonNull(card, "card"));
    }

    /**
     * Iterates from first slot to last (deal / fan order).
     *
     * @return iterator without remove; changing the hand structurally during iteration is undefined
     *     unless synchronized externally
     */
    @Override
    public Iterator<Card> iterator() {
        return Collections.unmodifiableList(cards).iterator();
    }

    /**
     * @return unmodifiable view of the hand order; Card objects are not copied
     */
    public List<Card> asUnmodifiableList() {
        return Collections.unmodifiableList(cards);
    }
}
