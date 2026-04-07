package oogasalad.model.uno.card;

/**
 * Skips the next player's turn. Runs after the card is on the discard pile but before the normal
 * end-of-play advance in {@link oogasalad.model.uno.action.CardPlayEffect}, so one advance here
 * plus the standard advance skips one seat.
 */
public final class SkipTurnEffect implements CardEffect {

  @Override
  public void apply(EffectContext context) {
    context.turnManager().advanceClockwise(1);
  }
}
