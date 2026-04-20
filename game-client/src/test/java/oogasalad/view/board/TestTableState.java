package oogasalad.view.board;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import oogasalad.model.data.Card;
import oogasalad.model.data.Deck;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.RoundResult;

/**
 * Lightweight mutable {@link GameTable} for view tests only.
 *
 * @author Michael Lei
 */
class TestTableState implements GameTable {

  private final List<String> seatOrder;
  private final Deck shoe = new Deck();
  private final Hand dealerHand = new Hand();
  private final Map<String, Hand> playerHands = new LinkedHashMap<>();
  private final Map<String, Integer> balances = new HashMap<>();
  private final Map<String, Integer> bets = new HashMap<>();
  private final Map<String, RoundResult> roundResults = new LinkedHashMap<>();
  private GamePhase phase = GamePhase.BETTING;
  private int activeSeatIndex;
  private boolean betsLocked;

  TestTableState(List<String> players, int startingBalance) {
    this.seatOrder = List.copyOf(players);
    for (String p : players) {
      playerHands.put(p, new Hand());
      balances.put(p, startingBalance);
      bets.put(p, 0);
    }
  }

  @Override public List<String> seatOrder() { return seatOrder; }
  @Override public Deck shoe() { return shoe; }
  @Override public void replaceShoe(Deck newShoe) { shoe.clear(); }
  @Override public Hand dealerHand() { return dealerHand; }
  @Override public Hand playerHand(String id) { return playerHands.get(id); }
  @Override public int balance(String id) { return balances.getOrDefault(id, 0); }
  @Override public void addBalance(String id, int delta) { balances.merge(id, delta, Integer::sum); }
  @Override public int bet(String id) { return bets.getOrDefault(id, 0); }
  @Override public void setBet(String id, int amt) { bets.put(id, amt); }
  @Override public GamePhase phase() { return phase; }
  @Override public void setPhase(GamePhase p) { this.phase = p; }
  @Override public int activeSeatIndex() { return activeSeatIndex; }
  @Override public void setActiveSeatIndex(int i) { activeSeatIndex = i; }
  @Override public String activePlayerId() { return seatOrder.get(activeSeatIndex); }
  @Override public boolean betsLocked() { return betsLocked; }
  @Override public void setBetsLocked(boolean b) { betsLocked = b; }
  @Override public boolean isPlayerInactive(String id) { return false; }
  @Override public void markPlayerInactive(String id) { }
  @Override public void clearHandsOnly() { dealerHand.clear(); playerHands.values().forEach(Hand::clear); }
  @Override public void clearHandsForNewRound() { clearHandsOnly(); bets.replaceAll((k, v) -> 0); }
  @Override public Card drawToHand(Hand hand) { Card c = shoe.drawFromTop(); hand.addCard(c); return c; }
  @Override public Map<String, RoundResult> roundResults() { return Collections.unmodifiableMap(roundResults); }
  @Override public void setRoundResult(String id, RoundResult r) { roundResults.put(id, r); }
  @Override public void clearRoundResults() { roundResults.clear(); }
}
