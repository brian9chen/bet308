package oogasalad.model.data;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Table zone holding an ordered sequence of card placements, each with a face-up or face-down flag.
 *
 * Draw pile: cards are usually face down; drawFromTop removes the top card (last index). Discard
 * pile: new plays use addToTop; the visible card is often face up. Community board or flop: order is
 * game state; some slots start face down and flip with setFaceUp. Muck: dead cards, often face down.
 *
 * Index 0 is the bottom of a stack or the first card in a board sequence. The top of a stack is the
 * last index, same idea as Deck so stock and draw pile behave consistently.
 *
 * This class does not enforce who may see a face-down card; it only stores orientation. Rules and
 * UI decide what to reveal.
 *
 * @author Brian Chen
 */
public class Pile implements Iterable<Pile.Entry> {

    /**
     * One slot in a pile: the card and whether it is face up (true) or face down (false), for
     * rendering and simple rules checks.
     *
     * @param card the card in this slot; must not be null
     * @param faceUp true when rank and suit should show for viewers who are allowed to see this slot
     */
    public record Entry(Card card, boolean faceUp) {

        public Entry {
            Objects.requireNonNull(card, "card");
        }

        /**
         * @return a new entry with the opposite orientation
         */
        public Entry flipped() {
            return new Entry(card, !faceUp);
        }
    }

    private final List<Entry> entries;

    /** Creates an empty pile. */
    public Pile() {
        this.entries = new ArrayList<>();
    }

    /**
     * Creates a pile whose bottom-to-top order matches the given collection. The list is copied.
     *
     * @param bottomToTop entries from bottom (index 0) to top
     */
    public Pile(Collection<? extends Entry> bottomToTop) {
        this.entries = new ArrayList<>(Objects.requireNonNull(bottomToTop, "bottomToTop"));
    }

    /**
     * @return number of slots in this pile
     */
    public int size() {
        return entries.size();
    }

    /**
     * @return true if there are no cards
     */
    public boolean isEmpty() {
        return entries.isEmpty();
    }

    /**
     * Removes every slot.
     */
    public void clear() {
        entries.clear();
    }

    /**
     * Pushes a card onto the top with the given visibility.
     *
     * @param card must not be null
     * @param faceUp whether rank and suit are visible
     */
    public void addToTop(Card card, boolean faceUp) {
        entries.add(new Entry(Objects.requireNonNull(card, "card"), faceUp));
    }

    /**
     * Inserts a card at the bottom (index 0), shifting existing slots.
     *
     * @param card must not be null
     * @param faceUp whether rank and suit are visible
     */
    public void addToBottom(Card card, boolean faceUp) {
        entries.add(0, new Entry(Objects.requireNonNull(card, "card"), faceUp));
    }

    /**
     * Pushes a fully specified slot onto the top.
     *
     * @param entry must not be null
     */
    public void addToTop(Entry entry) {
        entries.add(Objects.requireNonNull(entry, "entry"));
    }

    /**
     * Inserts a slot at the bottom.
     *
     * @param entry must not be null
     */
    public void addToBottom(Entry entry) {
        entries.add(0, Objects.requireNonNull(entry, "entry"));
    }

    /**
     * Appends a block on top; the first element of block ends up directly under the last.
     *
     * @param block must not be null; no element may be null
     */
    public void addAllToTop(Collection<? extends Entry> block) {
        Objects.requireNonNull(block, "block");
        for (Entry e : block) {
            entries.add(Objects.requireNonNull(e, "entry in block"));
        }
    }

    /**
     * Prepends a block on the bottom in iteration order; the first element of block becomes the new
     * bottom.
     *
     * @param block must not be null; no element may be null
     */
    public void addAllToBottom(Collection<? extends Entry> block) {
        Objects.requireNonNull(block, "block");
        List<Entry> copy = new ArrayList<>();
        for (Entry e : block) {
            copy.add(Objects.requireNonNull(e, "entry in block"));
        }
        entries.addAll(0, copy);
    }

    /**
     * @param index slot from 0 through size() exclusive
     * @return the entry at that index
     */
    public Entry getEntry(int index) {
        return entries.get(index);
    }

    /**
     * @param index slot from 0 through size() exclusive
     * @return the card at that index, ignoring orientation
     */
    public Card getCard(int index) {
        return entries.get(index).card();
    }

    /**
     * @param index slot from 0 through size() exclusive
     * @return whether that slot is face up
     */
    public boolean isFaceUp(int index) {
        return entries.get(index).faceUp();
    }

    /**
     * Sets visibility for one slot, for example flipping the hole card or revealing the flop.
     *
     * @param index slot from 0 through size() exclusive
     * @param faceUp new visibility
     */
    public void setFaceUp(int index, boolean faceUp) {
        Entry old = entries.get(index);
        if (old.faceUp() != faceUp) {
            entries.set(index, new Entry(old.card(), faceUp));
        }
    }

    /**
     * Toggles orientation for one slot.
     *
     * @param index slot from 0 through size() exclusive
     */
    public void flipAt(int index) {
        Entry old = entries.get(index);
        entries.set(index, new Entry(old.card(), !old.faceUp()));
    }

    /**
     * @return the top entry without removing it
     * @throws NoSuchElementException if the pile is empty
     */
    public Entry peekTop() {
        if (entries.isEmpty()) {
            throw new NoSuchElementException("pile is empty");
        }
        return entries.getLast();
    }

    /**
     * @return the bottom entry without removing it
     * @throws NoSuchElementException if the pile is empty
     */
    public Entry peekBottom() {
        if (entries.isEmpty()) {
            throw new NoSuchElementException("pile is empty");
        }
        return entries.getFirst();
    }

    /**
     * Removes and returns the top entry (drawing from stock or similar).
     *
     * @return the removed top entry
     * @throws NoSuchElementException if the pile is empty
     */
    public Entry drawFromTop() {
        if (entries.isEmpty()) {
            throw new NoSuchElementException("pile is empty");
        }
        return entries.removeLast();
    }

    /**
     * Removes and returns the bottom entry (unusual; house rules or tests).
     *
     * @return the removed bottom entry
     * @throws NoSuchElementException if the pile is empty
     */
    public Entry drawFromBottom() {
        if (entries.isEmpty()) {
            throw new NoSuchElementException("pile is empty");
        }
        return entries.removeFirst();
    }

    /**
     * Removes the first slot whose card equals the given card (Card.equals).
     *
     * @param card must not be null
     * @return true if a slot was removed
     */
    public boolean removeFirstMatching(Card card) {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).card().equals(card)) {
                entries.remove(i);
                return true;
            }
        }
        return false;
    }

    /**
     * Removes and returns the entry at the given index.
     *
     * @param index from 0 through size() exclusive
     * @return the removed entry
     */
    public Entry removeAt(int index) {
        return entries.remove(index);
    }

    /**
     * @param card must not be null
     * @return true if any slot holds this card
     * @throws NullPointerException if card is null
     */
    public boolean containsCard(Card card) {
        Objects.requireNonNull(card, "card");
        for (Entry e : entries) {
            if (e.card().equals(card)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Bottom-to-top iteration, same order as increasing index.
     */
    @Override
    public Iterator<Entry> iterator() {
        return Collections.unmodifiableList(entries).iterator();
    }

    /**
     * @return unmodifiable view from bottom to top
     */
    public List<Entry> asUnmodifiableList() {
        return Collections.unmodifiableList(entries);
    }
}
