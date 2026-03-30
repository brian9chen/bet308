package oogasalad.model.rules;

import java.util.List;
import oogasalad.model.data.Card;
import oogasalad.model.data.Deck;
import oogasalad.model.data.Hand;

/**
 * Mutable table session state exposed to rules. Implementations live in the table package; rules
 * depend only on this port, not on concrete runtime types.
 *
 * @author Michael Lei
 */
public interface GameTable {

  List<String> seatOrder();

  Deck shoe();

  void replaceShoe(Deck newShoe);

  Hand dealerHand();

  Hand playerHand(String playerId);

  int balance(String playerId);

  void addBalance(String playerId, int delta);

  int bet(String playerId);

  void setBet(String playerId, int amount);

  GamePhase phase();

  void setPhase(GamePhase phase);

  int activeSeatIndex();

  void setActiveSeatIndex(int index);

  String activePlayerId();

  boolean betsLocked();

  void setBetsLocked(boolean betsLocked);

  boolean isPlayerInactive(String playerId);

  void markPlayerInactive(String playerId);

  void clearHandsOnly();

  void clearHandsForNewRound();

  Card drawToHand(Hand hand);
}
