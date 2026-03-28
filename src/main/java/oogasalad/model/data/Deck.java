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
 * A mutable, ordered stack of {@link Card}s used as a draw pile before or during play. Order is
 * defined as {@linkplain #iterator() bottom-first}: index {@code 0} is the bottom of the deck;
 * the {@linkplain #drawFromTop() top card} is the last index. This matches a physical deck built
 * by stacking cards—the next card dealt comes off the top.
 *
 * Rules code chooses how lists of {@code Card}s are built (e.g. multiple copies for a shoe),
 * {@link #shuffle(Random) shuffles}, and moves cards to {@link Pile}s or hands. This class does not
 * encode game logic.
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
     * Creates a deck whose bottom-to-top order matches {@code bottomToTop}. The given collection
     * is copied; later changes to it do not affect this deck.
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
     * @return {@code true} if there are no cards
     */
    public boolean isEmpty() {
        return cards.isEmpty();
    }

    /**
     * Removes every card. Useful when resetting a table while reusing the same {@link Deck}
     * instance.
     */
    public void clear() {
        cards.clear();
    }

    /**
     * Places a card under the current stack (becomes the new bottom if the deck was empty).
     *
     * @param card card to add; must not be {@code null}
     * @throws NullPointerException if {@code card} is {@code null}
     */
    public void addToBottom(Card card) {
        cards.add(0, Objects.requireNonNull(card, "card"));
    }

    /**
     * Appends a card on top of the stack (drawn next by {@link #drawFromTop()}).
     *
     * @param card card to add; must not be {@code null}
     * @throws NullPointerException if {@code card} is {@code null}
     */
    public void addToTop(Card card) {
        cards.add(Objects.requireNonNull(card, "card"));
    }

    /**
     * Adds {@code toAdd} on the bottom in iteration order: the first element in {@code toAdd}
     * becomes the new bottom of this deck, the last element of {@code toAdd} sits just below the
     * deck's previous bottom card.
     *
     * @param toAdd cards to prepend as a block; must not be {@code null}
     * @throws NullPointerException if {@code toAdd} or any element is {@code null}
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
     * Adds {@code toAdd} on top in iteration order: the first element in {@code toAdd} is placed
     * below the last element of {@code toAdd} on this deck's top.
     *
     * @param toAdd cards to append; must not be {@code null}
     * @throws NullPointerException if {@code toAdd} or any element is {@code null}
     */
    public void addAllToTop(Collection<? extends Card> toAdd) {
        Objects.requireNonNull(toAdd, "toAdd");
        for (Card c : toAdd) {
            addToTop(Objects.requireNonNull(c, "card in toAdd"));
        }
    }

    /**
     * Randomly permutes this deck using {@code random}. To replay deals in tests, use a fixed-seed
     * {@link Random}.
     *
     * @param random source of entropy; must not be {@code null}
     * @throws NullPointerException if {@code random} is {@code null}
     */
    public void shuffle(Random random) {
        Collections.shuffle(cards, Objects.requireNonNull(random, "random"));
    }

    /**
     * @return the top card without removing it
     * @throws NoSuchElementException if {@link #isEmpty()}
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
     * @throws NoSuchElementException if {@link #isEmpty()}
     */
    public Card drawFromTop() {
        if (cards.isEmpty()) {
            throw new NoSuchElementException("deck is empty");
        }
        return cards.removeLast();
    }

    /**
     * Iteration runs from bottom to top (same order as building with repeated {@link #addToTop}).
     *
     * @return an iterator over this deck's cards; removal is unsupported
     */
    @Override
    public Iterator<Card> iterator() {
        return Collections.unmodifiableList(cards).iterator();
    }

    /**
     * @return an unmodifiable view from bottom to top (defensive against callers mutating list
     *     structure; {@link Card}s themselves remain as stored)
     */
    public List<Card> asUnmodifiableList() {
        return Collections.unmodifiableList(cards);
    }
}
