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
import java.util.ArrayList;
import oogasalad.model.uno.player.DefaultPlayersManager;
import oogasalad.model.uno.player.PlayersManager;
import oogasalad.model.uno.turn.DefaultTurnManager;
import oogasalad.model.uno.turn.TurnManager;

/**
 * UNO table mapped onto {@link GameTable}: draw pile = {@link #shoe()}, discard pile =
 * {@link #dealerHand()}, player hands unchanged. Turn order is owned by {@link TurnManager}.
 */
public final class UnoRulesTableState implements GameTable {

  private final Map<String, Hand> playerHands;
  private final Map<String, Integer> balances;
  private final Map<String, Integer> bets;
  private final Set<String> inactivePlayers;
  private final Map<String, RoundResult> roundResults;
  private final TurnManager turnManager;
  private final PlayersManager playersManager;

  private Deck shoe;
  private Hand discardPile;
  private GamePhase phase;
  private boolean betsLocked;
  private int pot;
  private int dealerButtonIndex;

  /**
   * @param seatOrder       clockwise player ids
   * @param startingBalance retained for API parity with blackjack (often unused for UNO)
   */
  public UnoRulesTableState(List<String> seatOrder, int startingBalance) {
    Objects.requireNonNull(seatOrder, "seatOrder");
    if (seatOrder.isEmpty()) {
      throw new IllegalArgumentException("need at least one player seat");
    }
    this.turnManager = new DefaultTurnManager(seatOrder);
    this.playersManager =
        new DefaultPlayersManager(new ArrayList<>(turnManager.getSeatOrder()));
    this.playerHands = new LinkedHashMap<>();
    this.balances = new HashMap<>();
    this.bets = new HashMap<>();
    this.inactivePlayers = new java.util.HashSet<>();
    this.roundResults = new LinkedHashMap<>();
    for (String id : turnManager.getSeatOrder()) {
      playerHands.put(id, new Hand());
      balances.put(id, startingBalance);
      bets.put(id, 0);
    }
    this.discardPile = new Hand();
    this.shoe = new Deck();
    this.phase = GamePhase.SETUP;
    this.betsLocked = false;
  }

  /** Turn order and reverse/skip; card effects use this alongside {@link GameTable}. */
  public TurnManager turnManager() {
    return turnManager;
  }

  /** Pending draw/skip tags between turns. */
  public PlayersManager playersManager() {
    return playersManager;
  }

  @Override
  public List<String> seatOrder() {
    return turnManager.getSeatOrder();
  }

  @Override
  public Deck shoe() {
    return shoe;
  }

  @Override
  public void replaceShoe(Deck newShoe) {
    this.shoe = Objects.requireNonNull(newShoe, "newShoe");
  }

  @Override
  public Hand dealerHand() {
    return discardPile;
  }

  @Override
  public void replaceDealerHand(Hand hand) {
    this.discardPile = Objects.requireNonNull(hand, "hand");
  }

  @Override
  public Hand playerHand(String playerId) {
    return Objects.requireNonNull(playerHands.get(playerId), "unknown player: " + playerId);
  }

  @Override
  public int balance(String playerId) {
    return balances.getOrDefault(playerId, 0);
  }

  @Override
  public void setBalance(String playerId, int chips) {
    balances.put(playerId, chips);
  }

  @Override
  public void addBalance(String playerId, int delta) {
    balances.merge(playerId, delta, Integer::sum);
  }

  @Override
  public int bet(String playerId) {
    return bets.getOrDefault(playerId, 0);
  }

  @Override
  public void setBet(String playerId, int amount) {
    bets.put(playerId, amount);
  }

  @Override
  public GamePhase phase() {
    return phase;
  }

  @Override
  public void setPhase(GamePhase phase) {
    this.phase = Objects.requireNonNull(phase, "phase");
  }

  @Override
  public int activeSeatIndex() {
    List<String> order = turnManager.getSeatOrder();
    return order.indexOf(turnManager.getCurrentPlayer());
  }

  @Override
  public void setActiveSeatIndex(int index) {
    List<String> order = turnManager.getSeatOrder();
    if (index < 0 || index >= order.size()) {
      throw new IndexOutOfBoundsException("seat index");
    }
    turnManager.setCurrentPlayer(order.get(index));
  }

  @Override
  public String activePlayerId() {
    return turnManager.getCurrentPlayer();
  }

  @Override
  public boolean betsLocked() {
    return betsLocked;
  }

  @Override
  public void setBetsLocked(boolean betsLocked) {
    this.betsLocked = betsLocked;
  }

  @Override
  public int pot() {
    return pot;
  }

  @Override
  public void setPot(int pot) {
    this.pot = pot;
  }

  @Override
  public int dealerButtonIndex() {
    return dealerButtonIndex;
  }

  @Override
  public void setDealerButtonIndex(int index) {
    this.dealerButtonIndex = index;
  }

  @Override
  public boolean isPlayerInactive(String playerId) {
    return inactivePlayers.contains(playerId);
  }

  @Override
  public void markPlayerInactive(String playerId) {
    inactivePlayers.add(playerId);
  }

  @Override
  public void clearInactivePlayers() {
    inactivePlayers.clear();
  }

  @Override
  public Set<String> inactivePlayersView() {
    return Collections.unmodifiableSet(inactivePlayers);
  }

  @Override
  public List<String> playersStillInHand() {
    return turnManager.getSeatOrder().stream()
        .filter(p -> !inactivePlayers.contains(p))
        .toList();
  }

  @Override
  public void clearHandsOnly() {
    for (String id : turnManager.getSeatOrder()) {
      playerHands.get(id).clear();
    }
    discardPile.clear();
    inactivePlayers.clear();
    List<String> order = turnManager.getSeatOrder();
    if (!order.isEmpty()) {
      turnManager.setCurrentPlayer(order.get(0));
    }
  }

  @Override
  public void clearHandsForNewRound() {
    clearHandsOnly();
    for (String id : turnManager.getSeatOrder()) {
      bets.put(id, 0);
    }
    betsLocked = false;
    roundResults.clear();
    if (playersManager instanceof DefaultPlayersManager d) {
      d.clearAllTags();
    }
  }

  @Override
  public Card drawToHand(Hand hand) {
    Card c = shoe.drawFromTop();
    hand.addCard(c);
    return c;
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

  /** Replaces discard pile (e.g. after reshuffle). */
  public void replaceDiscardPile(Hand hand) {
    replaceDealerHand(hand);
  }
}
