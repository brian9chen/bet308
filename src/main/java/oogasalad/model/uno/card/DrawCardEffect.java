package oogasalad.model.uno.card;

/** Next player (or tagged player) draws {@code count} cards. */
public final class DrawCardEffect implements CardEffect {

  private final int count;

  public DrawCardEffect(int count) {
    if (count <= 0) {
      throw new IllegalArgumentException("count must be positive");
    }
    this.count = count;
  }

  public int count() {
    return count;
  }

  @Override
  public void apply(EffectContext context) {
    // TODO: coordinate with PlayersManager / deck via RulesTableState adapter
  }
}
