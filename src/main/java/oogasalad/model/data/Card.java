package oogasalad.model.data;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Immutable card identity loaded from game data such as JSON. Two cards are equal when they have the
 * same id. Suit, rank, and attributes carry whatever the data file defined; this class does not
 * interpret them.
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
     * @param id stable unique key, for example hearts_ace or blue_skip
     * @param suit suit or color family, for example Hearts or Wild
     * @param rank face value or action name, for example Ace or Skip
     * @param attributes additional key-value data, or null if there are none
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
     * @return unmodifiable view of all extra attributes (never null)
     */
    public Map<String, Object> getAttributes() {
        return attributes;
    }

    /**
     * @param key attribute name
     * @return the value, or null if there is no such attribute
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
     * Wildcard-style match: a null suit or null rank means that dimension is ignored.
     *
     * @param suit suit to require, or null to ignore suit
     * @param rank rank to require, or null to ignore rank
     * @return true when every non-null argument equals the corresponding field on this card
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
