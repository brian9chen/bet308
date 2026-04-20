package oogasalad.model.authoring;

import java.util.List;

/**
 * Defines a deck's composition and draw/shuffle behavior. The deck is a template; at runtime, card
 * instances are created from the referenced card types and placed into a zone.
 *
 * @param id unique deck key
 * @param cards list of card-type references with counts
 * @param shuffle shuffle configuration
 * @param draw draw configuration
 * @param reshuffle auto-reshuffle policy
 * @author Michael Lei
 */
public record DeckDefinition(
    String id,
    List<DeckEntry> cards,
    ShuffleConfig shuffle,
    DrawConfig draw,
    ReshuffleConfig reshuffle
) {

  /** One entry in a deck: a card type and how many copies to include. */
  public record DeckEntry(String cardTypeId, int count) {}

  /** Shuffle strategy applied when building or reshuffling a deck. */
  public record ShuffleConfig(String strategy) {}

  /** Which end of the zone to draw from. */
  public record DrawConfig(String from) {}

  /** Whether the deck auto-reshuffles when the zone empties. */
  public record ReshuffleConfig(boolean whenEmpty) {}
}
