package oogasalad.model.data;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Random;

/**
 * Mutable ordered stack of cards for a draw pile before or during play. Index 0 is the bottom of the
 * deck and the last index is the top; the next card dealt is taken from the top. That matches a
 * physical deck built by stacking cards.
 *
 * Rules code decides how card lists are built (for example multiple copies for a shoe), when to
 * shuffle, and how cards move to piles or hands. This class does not encode game logic.
 *
 * @author Brian Chen
 */
public class Deck implements Iterable<Card> {

    private final List<Card> cards;

    /** Creates an empty deck. */
    public Deck() {
        this.cards = new ArrayList<>();
    }

    /**
     * Creates a deck whose bottom-to-top order matches the given collection. The collection is
     * copied, so later changes to it do not affect this deck.
     *
     * @param bottomToTop cards from bottom (first element) to top (last element)
     */
    public Deck(Collection<? extends Card> bottomToTop) {
        this.cards = new ArrayList<>(Objects.requireNonNull(bottomToTop, "bottomToTop"));
    }

    /**
     * @return number of cards currently in the deck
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
     * Removes every card. Useful when resetting a table while reusing the same deck instance.
     */
    public void clear() {
        cards.clear();
    }

    /**
     * Places a card under the current stack (the new bottom if the deck was empty).
     *
     * @param card card to add; must not be null
     * @throws NullPointerException if card is null
     */
    public void addToBottom(Card card) {
        cards.add(0, Objects.requireNonNull(card, "card"));
    }

    /**
     * Appends a card on top of the stack; drawFromTop takes it next.
     *
     * @param card card to add; must not be null
     * @throws NullPointerException if card is null
     */
    public void addToTop(Card card) {
        cards.add(Objects.requireNonNull(card, "card"));
    }

    /**
     * Adds a block on the bottom in iteration order: the first element of toAdd becomes the new
     * bottom, and the last element of toAdd sits just above the deck's previous bottom card.
     *
     * @param toAdd cards to prepend; must not be null
     * @throws NullPointerException if toAdd or any element is null
     */
    public void addAllToBottom(Collection<? extends Card> toAdd) {
        Objects.requireNonNull(toAdd, "toAdd");
        List<Card> block = new ArrayList<>();
        for (Card c : toAdd) {
            block.add(Objects.requireNonNull(c, "card in toAdd"));
        }
        cards.addAll(0, block);
    }

    /**
     * Adds a block on top in iteration order: the first element of toAdd is directly below the last
     * element of toAdd on this deck's top.
     *
     * @param toAdd cards to append; must not be null
     * @throws NullPointerException if toAdd or any element is null
     */
    public void addAllToTop(Collection<? extends Card> toAdd) {
        Objects.requireNonNull(toAdd, "toAdd");
        for (Card c : toAdd) {
            addToTop(Objects.requireNonNull(c, "card in toAdd"));
        }
    }

    /**
     * Randomly shuffles this deck. For repeatable tests, use a Random with a fixed seed.
     *
     * @param random source of entropy; must not be null
     * @throws NullPointerException if random is null
     */
    public void shuffle(Random random) {
        Collections.shuffle(cards, Objects.requireNonNull(random, "random"));
    }

    /**
     * @return the top card without removing it
     * @throws NoSuchElementException if the deck is empty
     */
    public Card peekTop() {
        if (cards.isEmpty()) {
            throw new NoSuchElementException("deck is empty");
        }
        return cards.getLast();
    }

    /**
     * Removes and returns the top card.
     *
     * @return the card that was on top
     * @throws NoSuchElementException if the deck is empty
     */
    public Card drawFromTop() {
        if (cards.isEmpty()) {
            throw new NoSuchElementException("deck is empty");
        }
        return cards.removeLast();
    }

    /**
     * Iteration runs from bottom to top, same order as building with repeated addToTop.
     *
     * @return iterator over this deck's cards; removal is not supported
     */
    @Override
    public Iterator<Card> iterator() {
        return Collections.unmodifiableList(cards).iterator();
    }

    /**
     * @return unmodifiable view from bottom to top; list structure cannot be changed through it;
     *     Card references are not copied
     */
    public List<Card> asUnmodifiableList() {
        return Collections.unmodifiableList(cards);
    }
}
