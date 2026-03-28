package oogasalad.model.data;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Immutable card identity loaded from game data (e.g. JSON). Two cards are equal if they share the
 * same {@link #getId() id}; suit, rank, and attributes describe display and rules.
 *
 * @author Brian Chen
 */
public class Card {

    private final String id;
    private final String suit;
    private final String rank;
    private final Map<String, Object> attributes;

    /**
     * Creates a card with fixed identity and a defensive copy of optional extra attributes.
     *
     * @param id         stable unique key (e.g. {@code hearts_ace}, {@code blue_skip})
     * @param suit       suit or color family (e.g. {@code Hearts}, {@code Wild})
     * @param rank       face value or action name (e.g. {@code Ace}, {@code Skip})
     * @param attributes additional key-value data; may be {@code null} for none
     */
    public Card(String id, String suit, String rank, Map<String, Object> attributes) {
        this.id = id;
        this.suit = suit;
        this.rank = rank;
        this.attributes = attributes != null
            ? Collections.unmodifiableMap(new HashMap<>(attributes))
            : Collections.emptyMap();
    }

    /** @return the card's unique id */
    public String getId() {
        return id;
    }

    /** @return suit or color */
    public String getSuit() {
        return suit;
    }

    /** @return rank or card type */
    public String getRank() {
        return rank;
    }

    /**
     * @param key attribute name
     * @return the value, or {@code null} if absent
     */
    public Object getAttribute(String key) {
        return attributes.get(key);
    }

    /**
     * @param key attribute name
     * @return whether this card defines the given attribute
     */
    public boolean hasAttribute(String key) {
        return attributes.containsKey(key);
    }

    /**
     * Wildcard-style match: {@code null} suit or {@code null} rank means "any" for that dimension.
     *
     * @param suit suit to require, or {@code null} to ignore suit
     * @param rank rank to require, or {@code null} to ignore rank
     * @return {@code true} if both non-{@code null} arguments equal this card's fields
     */
    public boolean matches(String suit, String rank) {
        boolean suitMatch = (suit == null || suit.equals(this.suit));
        boolean rankMatch = (rank == null || rank.equals(this.rank));
        return suitMatch && rankMatch;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Card c)) return false;
        return id.equals(c.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return rank + " of " + suit;
    }
}
