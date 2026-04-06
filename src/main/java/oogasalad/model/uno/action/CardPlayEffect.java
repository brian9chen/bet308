package oogasalad.model.uno.action;

import java.util.Optional;
import oogasalad.model.data.Card;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.GameAction;
import oogasalad.model.table.UnoRulesTableState;
import oogasalad.model.uno.UnoCardMapper;
import oogasalad.model.uno.card.EffectContext;

/** Moves the played card from the actor's hand to the discard pile and advances turn. */
public enum CardPlayEffect implements UnoActionEffect {
  INSTANCE;

  @Override
  public void execute(UnoRulesTableState table, GameAction action) {
    String cid =
        action.cardId().orElseThrow(() -> new IllegalStateException("PLAY_CARD needs cardId"));
    Hand hand = table.playerHand(action.playerId());
    Card played = findCardById(hand, cid).orElseThrow();
    hand.removeCard(played);
    table.dealerHand().addCard(played);
    table.turnManager().advanceClockwise(1);
    var uno = UnoCardMapper.toUno(played);
    uno.effect()
        .ifPresent(
            effect ->
                effect.apply(
                    new EffectContext(
                        table.turnManager(),
                        table.playersManager(),
                        table,
                        Optional.of(action.playerId()),
                        uno.effectPayload())));
  }

  private static Optional<Card> findCardById(Hand hand, String cardId) {
    for (Card c : hand) {
      if (c.getId().equals(cardId)) {
        return Optional.of(c);
      }
    }
    return Optional.empty();
  }
}
