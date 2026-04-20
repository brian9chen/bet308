package oogasalad.model.engine;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.data.Card;
import oogasalad.model.data.Deck;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.RoundResult;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.model.runtime.ZoneState;

/**
 * Adapts a zone-based {@link GameState} to the legacy {@link GameTable} interface so existing
 * Blackjack views can render an authored game without modification.
 *
 * <p>Zone mapping convention for Blackjack:
 * <ul>
 *   <li>{@code drawPile} → {@link #shoe()}</li>
 *   <li>{@code dealerHand} → {@link #dealerHand()}</li>
 *   <li>{@code hand_<playerId>} → {@link #playerHand(String)}</li>
 * </ul>
 *
 * @author Michael Lei
 */
public class GameTableAdapter implements GameTable {

  private static final Map<String, GamePhase> PHASE_MAP =
      Map.of(
          "setup", GamePhase.SETUP,
          "betting", GamePhase.BETTING,
          "initialDeal", GamePhase.PLAYING,
          "playerTurn", GamePhase.PLAYING,
          "dealerTurn", GamePhase.DEALER,
          "resolution", GamePhase.RESOLUTION,
          "cleanup", GamePhase.ROUND_COMPLETE);

  private final GameState gameState;

  public GameTableAdapter(GameState gameState) {
    this.gameState = gameState;
  }

  public GameState gameState() {
    return gameState;
  }

  @Override
  public List<String> seatOrder() {
    return gameState.turnOrder();
  }

  @Override
  public Deck shoe() {
    if (!gameState.hasZone("drawPile")) {
      return new Deck();
    }
    ZoneState zone = gameState.zone("drawPile");
    Deck deck = new Deck();
    for (CardInstance ci : zone.cards()) {
      deck.addToTop(toCard(ci));
    }
    return deck;
  }

  @Override
  public void replaceShoe(Deck newShoe) {
    // No-op: the authored engine manages its own state
  }

  @Override
  public Hand dealerHand() {
    return zoneToHand("dealerHand");
  }

  @Override
  public Hand playerHand(String playerId) {
    return zoneToHand("hand_" + playerId);
  }

  @Override
  public int balance(String playerId) {
    return gameState.player(playerId).balance();
  }

  @Override
  public void addBalance(String playerId, int delta) {
    gameState.player(playerId).addBalance(delta);
  }

  @Override
  public int bet(String playerId) {
    return gameState.player(playerId).currentBet();
  }

  @Override
  public void setBet(String playerId, int amount) {
    gameState.player(playerId).setCurrentBet(amount);
  }

  @Override
  public GamePhase phase() {
    String current = gameState.currentPhase();
    if (current == null) {
      return GamePhase.SETUP;
    }
    return PHASE_MAP.getOrDefault(current, GamePhase.PLAYING);
  }

  @Override
  public void setPhase(GamePhase phase) {
    // No-op: phase transitions managed by the interpreter
  }

  @Override
  public int activeSeatIndex() {
    String activeId = gameState.activePlayerId();
    if (activeId == null) {
      return 0;
    }
    int idx = gameState.turnOrder().indexOf(activeId);
    return idx >= 0 ? idx : 0;
  }

  @Override
  public void setActiveSeatIndex(int index) {
    if (index >= 0 && index < gameState.turnOrder().size()) {
      gameState.setActivePlayerId(gameState.turnOrder().get(index));
    }
  }

  @Override
  public String activePlayerId() {
    String active = gameState.activePlayerId();
    return active != null ? active : (gameState.turnOrder().isEmpty() ? "" : gameState.turnOrder().getFirst());
  }

  @Override
  public boolean betsLocked() {
    String phase = gameState.currentPhase();
    return phase != null && !"betting".equals(phase);
  }

  @Override
  public void setBetsLocked(boolean betsLocked) {
    // No-op
  }

  @Override
  public boolean isPlayerInactive(String playerId) {
    return !gameState.player(playerId).isActive();
  }

  @Override
  public void markPlayerInactive(String playerId) {
    gameState.player(playerId).setActive(false);
  }

  @Override
  public void clearHandsOnly() {
    for (ZoneState zs : gameState.zones().values()) {
      if (!"drawPile".equals(zs.zoneId())) {
        zs.clear();
      }
    }
  }

  @Override
  public void clearHandsForNewRound() {
    clearHandsOnly();
    for (PlayerState ps : gameState.players().values()) {
      ps.setCurrentBet(0);
    }
  }

  @Override
  public Card drawToHand(Hand hand) {
    ZoneState drawPile = gameState.zone("drawPile");
    CardInstance ci = drawPile.drawFromTop();
    Card card = toCard(ci);
    hand.addCard(card);
    return card;
  }

  @Override
  public Map<String, RoundResult> roundResults() {
    Map<String, RoundResult> result = new HashMap<>();
    for (Map.Entry<String, String> entry : gameState.roundResults().entrySet()) {
      String playerId = entry.getKey();
      String outcome = entry.getValue();
      int bet = gameState.player(playerId).currentBet();
      RoundResult rr =
          switch (outcome) {
            case "WIN" -> new RoundResult(RoundResult.WIN, bet);
            case "BUST" -> new RoundResult(RoundResult.BUST, -bet);
            case "PUSH" -> new RoundResult(RoundResult.PUSH, 0);
            case "LOSE" -> new RoundResult(RoundResult.LOSE, -bet);
            default -> new RoundResult("outcome." + outcome.toLowerCase(), 0);
          };
      result.put(playerId, rr);
    }
    return Collections.unmodifiableMap(result);
  }

  @Override
  public void setRoundResult(String playerId, RoundResult result) {
    gameState.setRoundResult(playerId, result.outcomeKey());
  }

  @Override
  public void clearRoundResults() {
    gameState.clearRoundResults();
  }

  /**
   * Returns whether the dealer's hole card should be hidden based on the current phase.
   */
  public boolean shouldHideDealerHoleCard() {
    String phase = gameState.currentPhase();
    return phase != null
        && !"dealerTurn".equals(phase)
        && !"resolution".equals(phase)
        && !"cleanup".equals(phase);
  }

  private Hand zoneToHand(String zoneId) {
    if (!gameState.hasZone(zoneId)) {
      return new Hand();
    }
    Hand hand = new Hand();
    for (CardInstance ci : gameState.zone(zoneId).cards()) {
      hand.addCard(toCard(ci));
    }
    return hand;
  }

  private Card toCard(CardInstance ci) {
    CardTemplate template = gameState.getCardTemplate(ci.cardTypeId());
    if (template == null) {
      return new Card(ci.instanceId(), "Unknown", "Unknown", null);
    }
    Map<String, Object> attrs = new HashMap<>();
    attrs.put("faceUp", ci.isFaceUp());
    attrs.put("instanceId", ci.instanceId());
    return new Card(ci.cardTypeId(), template.suit(), template.rank(), attrs);
  }
}
