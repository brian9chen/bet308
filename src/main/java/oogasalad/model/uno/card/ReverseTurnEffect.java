package oogasalad.model.uno.card;

/** Reverses seat order via {@link oogasalad.model.uno.turn.TurnManager}. */
public final class ReverseTurnEffect implements CardEffect {

  @Override
  public void apply(EffectContext context) {
    context.turnManager().reverseSeatOrder();
  }
}
