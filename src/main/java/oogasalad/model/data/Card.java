import java.util.Map;
import java.util.Collections;
import java.util.HashMap;

public class Card {

    // ---- Identity (immutable, set at construction from JSON) ----

    private final String id;                          // "hearts_ace", "blue_skip"
    private final String suit;                        // "Hearts", "Red", "Wild"
    private final String rank;                        // "Ace", "7", "Skip", "Draw Four"
    private final Map<String, Object> attributes;     // everything else

    // ---- Constructor ----

    public Card(String id, String suit, String rank, Map<String, Object> attributes) {
        this.id = id;
        this.suit = suit;
        this.rank = rank;
        this.attributes = attributes != null
            ? Collections.unmodifiableMap(new HashMap<>(attributes))
            : Collections.emptyMap();
    }

    // ---- Getters ----

    public String getId()    { return id; }
    public String getSuit()  { return suit; }
    public String getRank()  { return rank; }

    // ---- Attribute access ----

    public Object getAttribute(String key)     { return attributes.get(key); }
    public boolean hasAttribute(String key)    { return attributes.containsKey(key); }

    // ---- Convenience ----

    public boolean matches(String suit, String rank) {
        boolean suitMatch = (suit == null || suit.equals(this.suit));
        boolean rankMatch = (rank == null || rank.equals(this.rank));
        return suitMatch && rankMatch;
    }

    // ---- Identity ----

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Card c)) return false;
        return id.equals(c.id);
    }

    @Override
    public int hashCode() { return id.hashCode(); }

    @Override
    public String toString() { return rank + " of " + suit; }
}