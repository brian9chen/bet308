package oogasalad.model.data;

/**
 * Immutable card identity loaded from game data such as JSON. Two cards are equal when they have
 * the same id. Suit and rank carry whatever the data file defined; this class does not interpret
 * them.
 *
 * @author Brian Chen
 */
public class Card {

    private final String id;
    private final String suit;
    private final String rank;

    /**
     * Creates a card with fixed identity.
     *
     * @param id stable unique key, for example hearts_ace or blue_skip
     * @param suit suit or color family, for example Hearts or Wild
     * @param rank face value or action name, for example Ace or Skip
     */
    public Card(String id, String suit, String rank) {
        this.id = id;
        this.suit = suit;
        this.rank = rank;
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
