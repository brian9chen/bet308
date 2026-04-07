package oogasalad.model.uno.action;

import java.util.Locale;
import java.util.Optional;
import oogasalad.model.data.Card;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.GameAction;
import oogasalad.model.table.UnoRulesTableState;
import oogasalad.model.uno.UnoCardMapper;
import oogasalad.model.uno.card.EffectContext;

/**
 * Moves the played card from the actor's hand to the discard pile, applies {@link
 * oogasalad.model.uno.card.CardEffect}s (reverse, skip, draw tag) while the current player is still
 * the actor, then advances turn once. Effects run before advance so reverse/skip interact
 * correctly with play order.
 */
public enum CardPlayEffect implements UnoActionEffect {
  INSTANCE;

  @Override
  public void execute(UnoRulesTableState table, GameAction action) {
    String cid =
        action.cardId().orElseThrow(() -> new IllegalStateException("PLAY_CARD needs cardId"));
    Hand hand = table.playerHand(action.playerId());
    Card played = findCardById(hand, cid).orElseThrow();
    hand.removeCard(played);
    Card toDiscard = played;
    if (isWildCard(played) && action.wildChosenColor().isPresent()) {
      String color = action.wildChosenColor().get().toLowerCase(Locale.ROOT);
      toDiscard = new Card(played.getId(), color, played.getRank(), played.getAttributes());
    }
    table.dealerHand().addCard(toDiscard);
    var uno = UnoCardMapper.toUno(toDiscard);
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
    table.turnManager().advanceClockwise(1);
  }

  private static boolean isWildCard(Card played) {
    if (!played.hasAttribute(UnoCardMapper.ATTR_UNO_TYPE_ID)) {
      return false;
    }
    String tid = String.valueOf(played.getAttribute(UnoCardMapper.ATTR_UNO_TYPE_ID));
    String t = tid.toLowerCase(Locale.ROOT);
    return t.startsWith("wild_") || t.equals("wild");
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
