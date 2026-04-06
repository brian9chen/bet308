package oogasalad.model.uno.config;

import java.util.List;
import java.util.Objects;

/**
 * Deck definition for one printable UNO card archetype.
 *
 * @param typeId         stable id for this archetype (e.g. for matching config to runtime cards)
 * @param color          required color or "wild"
 * @param rank           numeric rank, or null when not applicable
 * @param effect         optional effect id resolved by {@link oogasalad.model.uno.card.CardEffectIds}
 * @param effectPayload  parameters for that effect (e.g. draw count)
 */
public record CardType(
    String typeId, String color, Integer rank, String effect, List<Object> effectPayload) {

  public CardType {
    Objects.requireNonNull(typeId, "typeId");
    Objects.requireNonNull(color, "color");
    effectPayload = effectPayload != null ? List.copyOf(effectPayload) : List.of();
  }
}
