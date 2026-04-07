package oogasalad.model.uno.end;

import java.util.List;
import java.util.Optional;
import oogasalad.model.table.UnoRulesTableState;
import oogasalad.model.uno.UnoCardMapper;
import oogasalad.model.uno.card.UNOCard;

/** {@link UnoReadOnlyView} over live {@link UnoRulesTableState}. */
public record UnoTableReadView(UnoRulesTableState table) implements UnoReadOnlyView {

  @Override
  public List<String> seatOrder() {
    return table.turnManager().getSeatOrder();
  }

  @Override
  public Optional<UNOCard> topDiscard() {
    var discard = table.dealerHand();
    if (discard.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(UnoCardMapper.toUno(discard.getCard(discard.size() - 1)));
  }

  @Override
  public int handSize(String playerId) {
    return table.playerHand(playerId).size();
  }
}
