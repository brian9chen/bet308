package oogasalad.model.uno.card;

/** Advances turn so the next player is skipped (implementation detail in rules). */
public final class SkipTurnEffect implements CardEffect {

  @Override
  public void apply(EffectContext context) {
    // TODO: call TurnManager to set next player to skip one seat
  }
}
