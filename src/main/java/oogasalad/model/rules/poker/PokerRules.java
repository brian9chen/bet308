package oogasalad.model.rules.poker;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import oogasalad.model.data.Deck;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.RoundResult;
import oogasalad.model.rules.ValidationResult;
import oogasalad.model.data.Card;
import oogasalad.model.rules.cards.StandardPlayingCards;

/**
 * Texas Hold'em poker rules. Implements the {@link GameRules} contract for a full poker session.
 *
 * <p>Game flow: BETTING (place bet triggers blinds + deal) -> PRE_FLOP (betting round) ->
 * FLOP (3 community cards + betting) -> TURN (1 community card + betting) ->
 * RIVER (1 community card + betting) -> SHOWDOWN -> RESOLUTION -> ROUND_COMPLETE.
 *
 * <p>Community cards are stored in the dealer hand slot on {@link GameTable}.
 * The human player is always seat 0 (button) in single-player.
 *
 * @author Brian Chen
 */
public final class PokerRules implements GameRules {

  private static final int HEADS_UP_SEAT_COUNT = 2;
  private static final int FLOP_CARD_COUNT = 3;
  private static final int SINGLE_COMMUNITY_CARD = 1;

  private final String gameId;
  private final int smallBlind;
  private final int bigBlind;
  private final int holeCardCount;
  private final int communityCardCount;

  private int dealerButtonIndex;
  private int currentBetToMatch;
  private int pot;
  private final Set<String> actedThisStreet = new HashSet<>();
  private final Map<String, Integer> streetContribution = new HashMap<>();

  /**
   * @param gameId             stable game identifier
   * @param smallBlind         small blind amount
   * @param bigBlind           big blind amount
   * @param holeCardCount      cards dealt to each player (typically 2)
   * @param communityCardCount total community cards at showdown (typically 5)
   */
  public PokerRules(
      String gameId, int smallBlind, int bigBlind, int holeCardCount, int communityCardCount) {
    this.gameId = Objects.requireNonNull(gameId, "gameId");
    this.smallBlind = smallBlind;
    this.bigBlind = bigBlind;
    this.holeCardCount = holeCardCount;
    this.communityCardCount = communityCardCount;
    this.dealerButtonIndex = 0;
  }

  @Override
  public String gameId() {
    return gameId;
  }

  public int smallBlind() {
    return smallBlind;
  }

  public int bigBlind() {
    return bigBlind;
  }

  public int dealerButtonIndex() {
    return dealerButtonIndex;
  }

  public int pot() {
    return pot;
  }

  public int currentBetToMatch() {
    return currentBetToMatch;
  }

  @Override
  public void setupTable(GameTable state, Random random) {
    Objects.requireNonNull(state, "state");
    Objects.requireNonNull(random, "random");
    Deck deck = new Deck(StandardPlayingCards.singleDeckOrdered());
    deck.shuffle(random);
    state.replaceShoe(deck);
    state.clearHandsForNewRound();
    resetStreetState();
    pot = 0;
    state.setPhase(GamePhase.BETTING);
  }

  @Override
  public ValidationResult validateAction(GameAction action, GameTable state) {
    Objects.requireNonNull(action, "action");
    Objects.requireNonNull(state, "state");
    return switch (action.type()) {
      case PLACE_BET -> validatePlaceBet(state);
      case FOLD -> validatePlayerAction(state, action.playerId());
      case CALL -> validateCall(state, action.playerId());
      case RAISE -> validateRaise(action, state);
      case CHECK -> validateCheck(state, action.playerId());
      case NEW_ROUND -> validateNewRound(state);
      default -> ValidationResult.invalid("Unsupported action for poker: " + action.type());
    };
  }

  @Override
  public void applyAction(GameAction action, GameTable state) {
    ValidationResult v = validateAction(action, state);
    if (!v.valid()) {
      throw new IllegalStateException(v.message().orElse("invalid"));
    }
    switch (action.type()) {
      case PLACE_BET -> applyPlaceBet(action, state);
      case FOLD -> applyFold(state, action.playerId());
      case CALL -> applyCall(state, action.playerId());
      case RAISE -> applyRaise(action, state);
      case CHECK -> applyCheck(state, action.playerId());
      case NEW_ROUND -> applyNewRound(state);
      default -> throw new IllegalStateException(action.type().name());
    }
  }

  @Override
  public void resolveRound(GameTable state) {
    collectBetsIntoPot(state);
    List<String> remaining = state.playersStillInHand();

    if (remaining.size() == 1) {
      awardPotToSoleWinner(state, remaining.get(0));
    } else {
      resolveShowdown(state, remaining);
    }
    state.setPhase(GamePhase.ROUND_COMPLETE);
  }

  @Override
  public List<ActionType> availableActions(String playerId, GameTable state) {
    Objects.requireNonNull(playerId, "playerId");
    Objects.requireNonNull(state, "state");
    List<ActionType> candidates = candidateActionsForPhase(state.phase());
    List<ActionType> legal = new ArrayList<>();
    for (ActionType type : candidates) {
      GameAction probe = type == ActionType.RAISE
          ? GameAction.raise(playerId, currentBetToMatch + bigBlind)
          : GameAction.of(type, playerId);
      if (validateAction(probe, state).valid()) {
        legal.add(type);
      }
    }
    return List.copyOf(legal);
  }

  @Override
  public int minCardsForDeal(GameTable state) {
    int players = state.seatOrder().size();
    return players * holeCardCount + communityCardCount;
  }

  // =========================================================================
  // Validation
  // =========================================================================

  private ValidationResult validatePlaceBet(GameTable state) {
    if (state.phase() != GamePhase.BETTING) {
      return ValidationResult.invalid("PLACE_BET only during BETTING phase");
    }
    return ValidationResult.ok();
  }

  private ValidationResult validatePlayerAction(GameTable state, String playerId) {
    if (!isPlayerActionPhase(state.phase())) {
      return ValidationResult.invalid("Cannot act outside a betting round");
    }
    if (!playerId.equals(state.activePlayerId())) {
      return ValidationResult.invalid("Not this player's turn");
    }
    if (state.isPlayerInactive(playerId)) {
      return ValidationResult.invalid("Player already folded");
    }
    return ValidationResult.ok();
  }

  private ValidationResult validateCall(GameTable state, String playerId) {
    ValidationResult base = validatePlayerAction(state, playerId);
    if (!base.valid()) {
      return base;
    }
    int owed = currentBetToMatch - streetContribution.getOrDefault(playerId, 0);
    if (owed <= 0) {
      return ValidationResult.invalid("Nothing to call — use CHECK");
    }
    return ValidationResult.ok();
  }

  private ValidationResult validateRaise(GameAction action, GameTable state) {
    ValidationResult base = validatePlayerAction(state, action.playerId());
    if (!base.valid()) {
      return base;
    }
    int raiseToAmount = action.amount().orElse(0);
    int minRaiseTo = currentBetToMatch + bigBlind;
    if (raiseToAmount < minRaiseTo) {
      return ValidationResult.invalid("Raise must be at least " + minRaiseTo);
    }
    int alreadyIn = streetContribution.getOrDefault(action.playerId(), 0);
    int needed = raiseToAmount - alreadyIn;
    if (needed > state.balance(action.playerId())) {
      return ValidationResult.invalid("Insufficient chips to raise");
    }
    return ValidationResult.ok();
  }

  private ValidationResult validateCheck(GameTable state, String playerId) {
    ValidationResult base = validatePlayerAction(state, playerId);
    if (!base.valid()) {
      return base;
    }
    int owed = currentBetToMatch - streetContribution.getOrDefault(playerId, 0);
    if (owed > 0) {
      return ValidationResult.invalid("Cannot check — must call " + owed + " or fold");
    }
    return ValidationResult.ok();
  }

  private ValidationResult validateNewRound(GameTable state) {
    if (state.phase() != GamePhase.ROUND_COMPLETE) {
      return ValidationResult.invalid("NEW_ROUND only after round completes");
    }
    return ValidationResult.ok();
  }

  // =========================================================================
  // Apply
  // =========================================================================

  private void applyPlaceBet(GameAction action, GameTable state) {
    postBlinds(state);
    dealHoleCards(state);
    state.setBetsLocked(true);
    setFirstActionPreFlop(state);
    state.setPhase(GamePhase.PRE_FLOP);
  }

  private void applyFold(GameTable state, String playerId) {
    state.markPlayerInactive(playerId);
    actedThisStreet.add(playerId);
    if (state.playersStillInHand().size() == 1) {
      state.setPhase(GamePhase.RESOLUTION);
      return;
    }
    advanceToNextActivePlayer(state);
    maybeAdvanceStreet(state);
  }

  private void applyCall(GameTable state, String playerId) {
    int owed = currentBetToMatch - streetContribution.getOrDefault(playerId, 0);
    int actualCall = Math.min(owed, state.balance(playerId));
    debitPlayer(state, playerId, actualCall);
    actedThisStreet.add(playerId);
    advanceToNextActivePlayer(state);
    maybeAdvanceStreet(state);
  }

  private void applyRaise(GameAction action, GameTable state) {
    String playerId = action.playerId();
    int raiseToAmount = action.amount().orElseThrow();
    int alreadyIn = streetContribution.getOrDefault(playerId, 0);
    int needed = raiseToAmount - alreadyIn;
    debitPlayer(state, playerId, needed);
    currentBetToMatch = raiseToAmount;
    actedThisStreet.clear();
    actedThisStreet.add(playerId);
    advanceToNextActivePlayer(state);
    maybeAdvanceStreet(state);
  }

  private void applyCheck(GameTable state, String playerId) {
    actedThisStreet.add(playerId);
    advanceToNextActivePlayer(state);
    maybeAdvanceStreet(state);
  }

  private void applyNewRound(GameTable state) {
    dealerButtonIndex = (dealerButtonIndex + 1) % state.seatOrder().size();
    state.clearHandsForNewRound();
    resetStreetState();
    pot = 0;
    Deck deck = new Deck(StandardPlayingCards.singleDeckOrdered());
    deck.shuffle(new Random());
    state.replaceShoe(deck);
    state.setPhase(GamePhase.BETTING);
  }

  // =========================================================================
  // Blind posting and dealing
  // =========================================================================

  private void postBlinds(GameTable state) {
    List<String> seats = state.seatOrder();
    int n = seats.size();
    boolean headsUp = n == HEADS_UP_SEAT_COUNT;

    int sbIdx = headsUp ? dealerButtonIndex : (dealerButtonIndex + 1) % n;
    int bbIdx = headsUp ? (dealerButtonIndex + 1) % n : (dealerButtonIndex + 2) % n;

    String sbPlayer = seats.get(sbIdx);
    String bbPlayer = seats.get(bbIdx);

    int sbAmount = Math.min(smallBlind, state.balance(sbPlayer));
    int bbAmount = Math.min(bigBlind, state.balance(bbPlayer));

    debitPlayer(state, sbPlayer, sbAmount);
    debitPlayer(state, bbPlayer, bbAmount);

    currentBetToMatch = bigBlind;
  }

  private void dealHoleCards(GameTable state) {
    for (int round = 0; round < holeCardCount; round++) {
      for (String playerId : state.seatOrder()) {
        state.drawToHand(state.playerHand(playerId));
      }
    }
  }

  private void setFirstActionPreFlop(GameTable state) {
    List<String> seats = state.seatOrder();
    int n = seats.size();
    boolean headsUp = n == HEADS_UP_SEAT_COUNT;
    int utgIdx = headsUp ? dealerButtonIndex : (dealerButtonIndex + 3) % n;
    state.setActiveSeatIndex(utgIdx);
  }

  // =========================================================================
  // Turn and street advancement
  // =========================================================================

  private void advanceToNextActivePlayer(GameTable state) {
    List<String> seats = state.seatOrder();
    int n = seats.size();
    int current = state.activeSeatIndex();
    for (int step = 1; step <= n; step++) {
      int nextIdx = (current + step) % n;
      String nextPlayer = seats.get(nextIdx);
      if (!state.isPlayerInactive(nextPlayer)) {
        state.setActiveSeatIndex(nextIdx);
        return;
      }
    }
  }

  private void maybeAdvanceStreet(GameTable state) {
    if (!allActivePlayersActed(state)) {
      return;
    }
    collectBetsIntoPot(state);
    resetStreetState();

    GamePhase nextPhase = nextStreetPhase(state.phase());
    if (nextPhase == null) {
      return;
    }
    if (nextPhase == GamePhase.SHOWDOWN) {
      state.setPhase(GamePhase.RESOLUTION);
      return;
    }
    dealCommunityCards(state, nextPhase);
    state.setPhase(nextPhase);
    setFirstActionPostFlop(state);
  }

  private boolean allActivePlayersActed(GameTable state) {
    for (String playerId : state.playersStillInHand()) {
      if (!actedThisStreet.contains(playerId)) {
        return false;
      }
    }
    return true;
  }

  private GamePhase nextStreetPhase(GamePhase current) {
    return switch (current) {
      case PRE_FLOP -> GamePhase.FLOP;
      case FLOP -> GamePhase.TURN;
      case TURN -> GamePhase.RIVER;
      case RIVER -> GamePhase.SHOWDOWN;
      default -> null;
    };
  }

  private void dealCommunityCards(GameTable state, GamePhase targetPhase) {
    int count = targetPhase == GamePhase.FLOP ? FLOP_CARD_COUNT : SINGLE_COMMUNITY_CARD;
    for (int i = 0; i < count; i++) {
      state.drawToHand(state.dealerHand());
    }
  }

  private void setFirstActionPostFlop(GameTable state) {
    List<String> seats = state.seatOrder();
    int n = seats.size();
    for (int step = 1; step <= n; step++) {
      int idx = (dealerButtonIndex + step) % n;
      if (!state.isPlayerInactive(seats.get(idx))) {
        state.setActiveSeatIndex(idx);
        return;
      }
    }
  }

  // =========================================================================
  // Resolution
  // =========================================================================

  private void awardPotToSoleWinner(GameTable state, String winner) {
    int totalPot = pot + sumCurrentBets(state);
    state.addBalance(winner, totalPot);
    int netGain = totalPot - state.bet(winner);
    state.setRoundResult(winner, new RoundResult(RoundResult.POT_WIN, netGain));
    for (String p : state.seatOrder()) {
      if (!p.equals(winner)) {
        state.setRoundResult(p,
            state.isPlayerInactive(p)
                ? new RoundResult(RoundResult.FOLD, -state.bet(p))
                : new RoundResult(RoundResult.LOSE, -state.bet(p)));
      }
    }
  }

  private void resolveShowdown(GameTable state, List<String> remaining) {
    List<Card> community = state.dealerHand().asUnmodifiableList();
    String bestPlayer = null;
    HandRank bestRank = null;

    for (String playerId : remaining) {
      List<Card> hole = state.playerHand(playerId).asUnmodifiableList();
      HandRank rank = PokerHandEvaluator.bestHand(hole, community);
      if (bestRank == null || rank.compareTo(bestRank) > 0) {
        bestRank = rank;
        bestPlayer = playerId;
      }
    }

    int totalPot = pot + sumCurrentBets(state);
    if (bestPlayer != null) {
      state.addBalance(bestPlayer, totalPot);
    }
    for (String p : state.seatOrder()) {
      int invested = state.bet(p);
      if (p.equals(bestPlayer)) {
        state.setRoundResult(p, new RoundResult(RoundResult.POT_WIN, totalPot - invested));
      } else if (state.isPlayerInactive(p)) {
        state.setRoundResult(p, new RoundResult(RoundResult.FOLD, -invested));
      } else {
        state.setRoundResult(p, new RoundResult(RoundResult.LOSE, -invested));
      }
    }
  }

  // =========================================================================
  // Helpers
  // =========================================================================

  private void debitPlayer(GameTable state, String playerId, int amount) {
    state.addBalance(playerId, -amount);
    state.setBet(playerId, state.bet(playerId) + amount);
    streetContribution.merge(playerId, amount, Integer::sum);
  }

  private void collectBetsIntoPot(GameTable state) {
    for (String playerId : state.seatOrder()) {
      pot += state.bet(playerId);
      state.setBet(playerId, 0);
    }
  }

  private int sumCurrentBets(GameTable state) {
    int total = 0;
    for (String p : state.seatOrder()) {
      total += state.bet(p);
    }
    return total;
  }

  private void resetStreetState() {
    currentBetToMatch = 0;
    actedThisStreet.clear();
    streetContribution.clear();
  }

  private static boolean isPlayerActionPhase(GamePhase phase) {
    return phase == GamePhase.PRE_FLOP
        || phase == GamePhase.FLOP
        || phase == GamePhase.TURN
        || phase == GamePhase.RIVER;
  }

  private static List<ActionType> candidateActionsForPhase(GamePhase phase) {
    if (phase == GamePhase.BETTING) {
      return List.of(ActionType.PLACE_BET);
    }
    if (isPlayerActionPhase(phase)) {
      return List.of(ActionType.FOLD, ActionType.CALL, ActionType.RAISE, ActionType.CHECK);
    }
    if (phase == GamePhase.ROUND_COMPLETE) {
      return List.of(ActionType.NEW_ROUND);
    }
    return List.of();
  }

}
