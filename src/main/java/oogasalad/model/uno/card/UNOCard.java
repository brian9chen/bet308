package oogasalad.model.uno.card;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Runtime UNO card instance (distinct from {@link oogasalad.model.data.Card} JSON transport).
 *
 * @param typeId         archetype id (mirrors {@link oogasalad.model.uno.config.CardType#typeId()})
 * @param id             stable unique id for this physical card
 * @param color          required color or wild
 * @param rank           number or face value, if applicable
 * @param effect         optional play effect (from deck build / {@link CardEffectIds})
 * @param effectPayload  payload copied from {@link oogasalad.model.uno.config.CardType#effectPayload()}
 */
public final class UNOCard {

  private final String typeId;
  private final String id;
  private final String color;
  private final Integer rank;
  private final CardEffect effect;
  private final List<Object> effectPayload;

  public UNOCard(
      String typeId,
      String id,
      String color,
      Integer rank,
      CardEffect effect,
      List<Object> effectPayload) {
    this.typeId = Objects.requireNonNull(typeId, "typeId");
    this.id = Objects.requireNonNull(id, "id");
    this.color = Objects.requireNonNull(color, "color");
    this.rank = rank;
    this.effect = effect;
    this.effectPayload = effectPayload != null ? List.copyOf(effectPayload) : List.of();
  }

  public String typeId() {
    return typeId;
  }

  public String id() {
    return id;
  }

  public String color() {
    return color;
  }

  public Optional<Integer> rank() {
    return Optional.ofNullable(rank);
  }

  public Optional<CardEffect> effect() {
    return Optional.ofNullable(effect);
  }

  public List<Object> effectPayload() {
    return effectPayload;
  }
}
