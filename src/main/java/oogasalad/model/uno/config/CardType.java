package oogasalad.model.uno.config;

import java.util.Collections;
import java.util.Map;

/**
 * Deck definition for one printable UNO card archetype (color, rank, optional effect payload).
 *
 * @param color  required color or "wild"
 * @param rank   numeric or face rank, or null when not applicable
 * @param effect optional effect map, e.g. {@code DRAW_CARD -> 4}
 */
public record CardType(String color, Integer rank, Map<String, Object> effect) {

  public CardType {
    effect =
        effect != null ? Map.copyOf(effect) : Collections.<String, Object>emptyMap();
  }
}
