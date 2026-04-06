package oogasalad.model.table;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import oogasalad.model.data.Card;
import oogasalad.model.data.Deck;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.RoundResult;

/**
 * Mutable runtime snapshot of the table. The engine or tests own the instance; rules receive it as
 * a GameTable on each call.
 *
 * @author Michael Lei
 */
public final class RulesTableState implements GameTable {

  public static final String DEALER_ID = "DEALER";

  private final List<String> seatOrder;
  private final Map<String, Hand> playerHands;
  private final Map<String, Integer> balances;
  private final Map<String, Integer> bets;
  /** Players who stood, busted, or doubled and may not hit again. */
  private final Set<String> inactivePlayers;
  private final Map<String, RoundResult> roundResults;

  private Deck shoe;
  private Hand dealerHand;
  private GamePhase phase;
  private int activeSeatIndex;
  private boolean betsLocked;
  private int pot;
  private int dealerButtonIndex;

  /**
   * @param seatOrder player ids clockwise without dealer
   * @param startingBalance chips per player at session start
   */
  public RulesTableState(List<String> seatOrder, int startingBalance) {
    this.seatOrder = List.copyOf(Objects.requireNonNull(seatOrder, "seatOrder"));
    if (this.seatOrder.isEmpty()) {
      throw new IllegalArgumentException("need at least one player seat");
    }
    this.playerHands = new LinkedHashMap<>();
    this.balances = new HashMap<>();
    this.bets = new HashMap<>();
    this.inactivePlayers = new java.util.HashSet<>();
    this.roundResults = new LinkedHashMap<>();
    for (String id : this.seatOrder) {
      playerHands.put(id, new Hand());
      balances.put(id, startingBalance);
      bets.put(id, 0);
    }
    this.dealerHand = new Hand();
    this.shoe = new Deck();
    this.phase = GamePhase.SETUP;
    this.activeSeatIndex = 0;
    this.betsLocked = false;
  }

  public List<String> seatOrder() {
    return Collections.unmodifiableList(seatOrder);
  }

  public Deck shoe() {
    return shoe;
  }

  public void replaceShoe(Deck newShoe) {
    this.shoe = Objects.requireNonNull(newShoe, "newShoe");
  }

  public Hand dealerHand() {
    return dealerHand;
  }

  public void replaceDealerHand(Hand hand) {
    this.dealerHand = Objects.requireNonNull(hand, "hand");
  }

  public Hand playerHand(String playerId) {
    return Objects.requireNonNull(playerHands.get(playerId), "unknown player: " + playerId);
  }

  public Map<String, Hand> playerHandsView() {
    Map<String, Hand> copy = new LinkedHashMap<>();
    playerHands.forEach((k, v) -> copy.put(k, v));
    return Collections.unmodifiableMap(copy);
  }

  public int balance(String playerId) {
    return balances.getOrDefault(playerId, 0);
  }

  public void setBalance(String playerId, int chips) {
    balances.put(playerId, chips);
  }

  public void addBalance(String playerId, int delta) {
    balances.merge(playerId, delta, Integer::sum);
  }

  public int bet(String playerId) {
    return bets.getOrDefault(playerId, 0);
  }

  public void setBet(String playerId, int amount) {
    bets.put(playerId, amount);
  }

  public GamePhase phase() {
    return phase;
  }

  public void setPhase(GamePhase phase) {
    this.phase = Objects.requireNonNull(phase, "phase");
  }

  public int activeSeatIndex() {
    return activeSeatIndex;
  }

  public void setActiveSeatIndex(int index) {
    if (index < 0 || index >= seatOrder.size()) {
      throw new IndexOutOfBoundsException("seat index");
    }
    this.activeSeatIndex = index;
  }

  public String activePlayerId() {
    return seatOrder.get(activeSeatIndex);
  }

  public boolean betsLocked() {
    return betsLocked;
  }

  public void setBetsLocked(boolean betsLocked) {
    this.betsLocked = betsLocked;
  }

  public int pot() {
    return pot;
  }

  public void setPot(int pot) {
    this.pot = pot;
  }

  public int dealerButtonIndex() {
    return dealerButtonIndex;
  }

  public void setDealerButtonIndex(int dealerButtonIndex) {
    this.dealerButtonIndex = dealerButtonIndex;
  }

  public boolean isPlayerInactive(String playerId) {
    return inactivePlayers.contains(playerId);
  }

  public void markPlayerInactive(String playerId) {
    inactivePlayers.add(playerId);
  }

  public void clearInactivePlayers() {
    inactivePlayers.clear();
  }

  public Set<String> inactivePlayersView() {
    return Collections.unmodifiableSet(inactivePlayers);
  }

  /**
   * Clears dealt cards and turn flags; keeps current bets until settlement.
   */
  public void clearHandsOnly() {
    for (String id : seatOrder) {
      playerHands.get(id).clear();
    }
    dealerHand.clear();
    inactivePlayers.clear();
    activeSeatIndex = 0;
  }

  /**
   * Clears hands, bets, and betting flags for a new betting round.
   */
  public void clearHandsForNewRound() {
    clearHandsOnly();
    for (String id : seatOrder) {
      bets.put(id, 0);
    }
    betsLocked = false;
    activeSeatIndex = 0;
    roundResults.clear();
  }

  /**
   * Draws the top card from the shoe into a hand.
   *
   * @param hand destination hand
   * @return drawn card
   */
  public Card drawToHand(Hand hand) {
    Card c = shoe.drawFromTop();
    hand.addCard(c);
    return c;
  }

  public List<String> playersStillInHand() {
    return seatOrder.stream().filter(p -> !inactivePlayers.contains(p)).toList();
  }

  @Override
  public Map<String, RoundResult> roundResults() {
    return Collections.unmodifiableMap(roundResults);
  }

  @Override
  public void setRoundResult(String playerId, RoundResult result) {
    roundResults.put(
        Objects.requireNonNull(playerId, "playerId"),
        Objects.requireNonNull(result, "result"));
  }

  @Override
  public void clearRoundResults() {
    roundResults.clear();
  }
}
