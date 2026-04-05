package oogasalad.model.uno.card;

import java.util.Objects;
import java.util.Optional;

/**
 * Runtime UNO card instance (distinct from {@link oogasalad.model.data.Card} JSON transport).
 *
 * @param id     stable unique id for this physical card
 * @param color  required color or wild
 * @param rank   number or face value, if applicable
 * @param effect optional play effect
 */
public final class UNOCard {

  private final String id;
  private final String color;
  private final Integer rank;
  private final CardEffect effect;

  public UNOCard(String id, String color, Integer rank, CardEffect effect) {
    this.id = Objects.requireNonNull(id, "id");
    this.color = Objects.requireNonNull(color, "color");
    this.rank = rank;
    this.effect = effect;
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
}
