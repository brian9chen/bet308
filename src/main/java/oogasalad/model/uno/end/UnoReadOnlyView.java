package oogasalad.model.uno.end;

import java.util.List;
import java.util.Optional;
import oogasalad.model.uno.card.UNOCard;

/** Read-only snapshot for end-of-game and win detection policies. */
public interface UnoReadOnlyView {

  List<String> seatOrder();

  Optional<UNOCard> topDiscard();

  int handSize(String playerId);
}
