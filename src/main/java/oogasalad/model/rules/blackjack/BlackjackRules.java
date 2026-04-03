package oogasalad.model.rules.blackjack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.RoundResult;
import oogasalad.model.rules.ValidationResult;
import oogasalad.model.rules.dealing.InitialDealStrategy;

/**
 * Blackjack rules implementation. Holds policies and table parameters. Use BlackjackRuleFactory to
 * construct.
 *
 * @author Michael Lei
 */
public final class BlackjackRules implements GameRules {

  private final String gameId;
  private final int tableMinBet;
  private final int tableMaxBet;
  private final BlackjackHandEvaluator handEvaluator;
  private final DeckFactory deckFactory;
  private final ShuffleStrategy shuffleStrategy;
  private final InitialDealStrategy initialDealStrategy;
  private final DealerDrawPolicy dealerDrawPolicy;
  private final BlackjackPayoutPolicy payoutPolicy;
  private final int doubleDownHandSize;
  private final int doubleDownStakeMultiplier;
  private final Set<String> initialBetPlayers = new HashSet<>();

  /**
   * @param gameId stable id
   * @param tableMinBet minimum bet
   * @param tableMaxBet maximum bet
   * @param handEvaluator hand scoring
   * @param deckFactory shoe factory
   * @param shuffleStrategy shuffle implementation
   * @param initialDealStrategy first deal
   * @param dealerDrawPolicy dealer hit rule
   * @param payoutPolicy payouts
   * @param doubleDownHandSize cards required to double
   * @param doubleDownStakeMultiplier bet multiplier after double
   */
  BlackjackRules(
      String gameId,
      int tableMinBet,
      int tableMaxBet,
      BlackjackHandEvaluator handEvaluator,
      DeckFactory deckFactory,
      ShuffleStrategy shuffleStrategy,
      InitialDealStrategy initialDealStrategy,
      DealerDrawPolicy dealerDrawPolicy,
      BlackjackPayoutPolicy payoutPolicy,
      int doubleDownHandSize,
      int doubleDownStakeMultiplier) {
    this.gameId = Objects.requireNonNull(gameId, "gameId");
    this.tableMinBet = tableMinBet;
    this.tableMaxBet = tableMaxBet;
    this.handEvaluator = Objects.requireNonNull(handEvaluator, "handEvaluator");
    this.deckFactory = Objects.requireNonNull(deckFactory, "deckFactory");
    this.shuffleStrategy = Objects.requireNonNull(shuffleStrategy, "shuffleStrategy");
    this.initialDealStrategy = Objects.requireNonNull(initialDealStrategy, "initialDealStrategy");
    this.dealerDrawPolicy = Objects.requireNonNull(dealerDrawPolicy, "dealerDrawPolicy");
    this.payoutPolicy = Objects.requireNonNull(payoutPolicy, "payoutPolicy");
    this.doubleDownHandSize = doubleDownHandSize;
    this.doubleDownStakeMultiplier = doubleDownStakeMultiplier;
  }

  @Override
  public String gameId() {
    return gameId;
  }

  @Override
  public void setupTable(GameTable state, Random random) {
    Objects.requireNonNull(state, "state");
    Objects.requireNonNull(random, "random");
    // Duplicate deck-construction path for now; engine-level placeholder builder exists temporarily.
    var deck = deckFactory.createDeck();
    shuffleStrategy.shuffle(deck, random);
    state.replaceShoe(deck);
    state.clearHandsForNewRound();
    state.setPhase(GamePhase.BETTING);
    initialBetPlayers.clear();
  }

  @Override
  public ValidationResult validateAction(GameAction action, GameTable state) {
    Objects.requireNonNull(action, "action");
    Objects.requireNonNull(state, "state");
    String pid = action.playerId();
    return switch (action.type()) {
      case PLACE_BET -> validatePlaceBet(action, state, pid);
      case DEAL -> validateDeal(state, pid);
      case HIT -> validateHit(state, pid);
      case STAND -> validateStand(state, pid);
      case DOUBLE_DOWN -> validateDouble(state, pid, action);
      case NEW_ROUND -> validateNewRound(state, pid);
      default -> ValidationResult.invalid("Unsupported action for blackjack: " + action.type());
    };
  }

  private ValidationResult validatePlaceBet(GameAction action, GameTable state, String pid) {
    if (state.phase() != GamePhase.BETTING) {
      return ValidationResult.invalid("Bets only during BETTING");
    }
    if (state.betsLocked()) {
      return ValidationResult.invalid("Bets are locked");
    }
    int amount = action.amount().orElse(0);
    if (amount < tableMinBet || amount > tableMaxBet) {
      return ValidationResult.invalid("Bet outside table limits");
    }
    int available = state.balance(pid) + state.bet(pid);
    if (amount > available) {
      return ValidationResult.invalid("Insufficient balance");
    }
    return ValidationResult.ok();
  }

  private ValidationResult validateDeal(GameTable state, String pid) {
    if (state.phase() != GamePhase.BETTING) {
      return ValidationResult.invalid("DEAL only from BETTING");
    }
    for (String seat : state.seatOrder()) {
      int b = state.bet(seat);
      if (b < tableMinBet || b > tableMaxBet) {
        return ValidationResult.invalid("Every player must place a valid bet before DEAL");
      }
    }
    int needed = initialDealStrategy.cardsRequiredForInitialDeal(state.seatOrder().size());
    if (state.shoe().size() < needed) {
      return ValidationResult.invalid("Shoe is exhausted; call setupTable");
    }
    return ValidationResult.ok();
  }

  private ValidationResult validateHit(GameTable state, String pid) {
    if (state.phase() != GamePhase.PLAYING) {
      return ValidationResult.invalid("HIT only during PLAYING");
    }
    if (!pid.equals(state.activePlayerId())) {
      return ValidationResult.invalid("Not this player's turn");
    }
    if (state.isPlayerInactive(pid)) {
      return ValidationResult.invalid("Hand is closed");
    }
    Hand h = state.playerHand(pid);
    if (handEvaluator.isBust(h)) {
      return ValidationResult.invalid("Already bust");
    }
    if (handEvaluator.bestTotal(h) >= handEvaluator.bustThreshold()) {
      return ValidationResult.invalid("Cannot hit at or above bust threshold");
    }
    if (state.shoe().isEmpty()) {
      return ValidationResult.invalid("Shoe is empty");
    }
    return ValidationResult.ok();
  }

  private ValidationResult validateStand(GameTable state, String pid) {
    if (state.phase() != GamePhase.PLAYING) {
      return ValidationResult.invalid("STAND only during PLAYING");
    }
    if (!pid.equals(state.activePlayerId())) {
      return ValidationResult.invalid("Not this player's turn");
    }
    if (state.isPlayerInactive(pid)) {
      return ValidationResult.invalid("Hand is closed");
    }
    return ValidationResult.ok();
  }

  private ValidationResult validateDouble(GameTable state, String pid, GameAction action) {
    if (state.phase() != GamePhase.PLAYING) {
      return ValidationResult.invalid("DOUBLE only during PLAYING");
    }
    if (!pid.equals(state.activePlayerId())) {
      return ValidationResult.invalid("Not this player's turn");
    }
    Hand h = state.playerHand(pid);
    if (h.size() != doubleDownHandSize) {
      return ValidationResult.invalid("DOUBLE only with configured hand size");
    }
    if (state.isPlayerInactive(pid)) {
      return ValidationResult.invalid("Hand is closed");
    }
    int extra = state.bet(pid);
    if (state.balance(pid) < extra) {
      return ValidationResult.invalid("Insufficient balance to double");
    }
    if (state.shoe().isEmpty()) {
      return ValidationResult.invalid("Shoe is empty");
    }
    return ValidationResult.ok();
  }

  private ValidationResult validateNewRound(GameTable state, String pid) {
    if (state.phase() != GamePhase.ROUND_COMPLETE) {
      return ValidationResult.invalid("NEW_ROUND only after round completes");
    }
    if (!state.seatOrder().contains(pid)) {
      return ValidationResult.invalid("Unknown player");
    }
    return ValidationResult.ok();
  }

  @Override
  public void applyAction(GameAction action, GameTable state) {
    ValidationResult v = validateAction(action, state);
    if (!v.valid()) {
      throw new IllegalStateException(v.message().orElse("invalid"));
    }
    switch (action.type()) {
      case PLACE_BET -> applyPlaceBet(action, state);
      case DEAL -> applyDeal(state);
      case HIT -> applyHit(state, action.playerId());
      case STAND -> applyStand(state, action.playerId());
      case DOUBLE_DOWN -> applyDouble(state, action.playerId());
      case NEW_ROUND -> applyNewRound(state);
      default -> throw new IllegalStateException(action.type().name());
    }
  }

  private void applyPlaceBet(GameAction action, GameTable state) {
    String pid = action.playerId();
    int amount = action.amount().orElseThrow();
    int prev = state.bet(pid);
    if (prev > 0) {
      state.addBalance(pid, prev);
    }
    state.addBalance(pid, -amount);
    state.setBet(pid, amount);
    initialBetPlayers.add(pid);
    if (initialBetPlayers.containsAll(state.seatOrder())) {
      kickOffGame(state);
    }
  }

  /**
   * Kicks off round play by applying the initial deal transition.
   *
   * @param state mutable table state
   */
  public void kickOffGame(GameTable state) {
    Objects.requireNonNull(state, "state");
    ValidationResult validation = validateDeal(state, state.activePlayerId());
    if (!validation.valid()) {
      throw new IllegalStateException(validation.message().orElse("DEAL is invalid"));
    }
    applyDeal(state);
    initialBetPlayers.clear();
  }

  private void applyDeal(GameTable state) {
    state.setBetsLocked(true);
    // state.clearHandsOnly(); // NOTE: removed so initial bet is not cleared; may need to clear cards in hand
    initialDealStrategy.dealInitialHands(state);
    Hand dealer = state.dealerHand();
    boolean dealerNatural = handEvaluator.isNaturalBlackjack(dealer);
    for (String seat : state.seatOrder()) {
      Hand ph = state.playerHand(seat);
      if (handEvaluator.isNaturalBlackjack(ph)) {
        state.markPlayerInactive(seat);
      }
    }
    if (dealerNatural) {
      for (String seat : state.seatOrder()) {
        state.markPlayerInactive(seat);
      }
      state.setPhase(GamePhase.RESOLUTION);
      return;
    }
    boolean anyNonNaturalPlayer = false;
    for (String seat : state.seatOrder()) {
      if (!handEvaluator.isNaturalBlackjack(state.playerHand(seat))) {
        anyNonNaturalPlayer = true;
        break;
      }
    }
    if (!anyNonNaturalPlayer) {
      state.setPhase(GamePhase.RESOLUTION);
      return;
    }
    state.setPhase(GamePhase.PLAYING);
    state.setActiveSeatIndex(firstPlayerNeedingAction(state));
  }

  private void applyHit(GameTable state, String pid) {
    state.drawToHand(state.playerHand(pid));
    Hand h = state.playerHand(pid);
    if (handEvaluator.isBust(h) || handEvaluator.bestTotal(h) == handEvaluator.bustThreshold()) {
      state.markPlayerInactive(pid);
      advanceAfterPlayer(state);
    }
  }

  private void applyStand(GameTable state, String pid) {
    state.markPlayerInactive(pid);
    advanceAfterPlayer(state);
  }

  private void applyDouble(GameTable state, String pid) {
    int extra = state.bet(pid);
    state.addBalance(pid, -extra);
    state.setBet(pid, extra * doubleDownStakeMultiplier);
    state.drawToHand(state.playerHand(pid));
    state.markPlayerInactive(pid);
    advanceAfterPlayer(state);
  }

  private void applyNewRound(GameTable state) {
    state.clearHandsForNewRound();
    state.setPhase(GamePhase.BETTING);
    initialBetPlayers.clear();
  }

  private void advanceAfterPlayer(GameTable state) {
    if (state.phase() != GamePhase.PLAYING) {
      return;
    }
    Integer next = nextActingSeatIndex(state);
    if (next == null) {
      finishPlayerPhase(state);
    } else {
      state.setActiveSeatIndex(next);
    }
  }

  private void finishPlayerPhase(GameTable state) {
    if (!anyPlayerNotBust(state)) {
      state.setPhase(GamePhase.RESOLUTION);
      return;
    }
    playDealer(state);
    state.setPhase(GamePhase.RESOLUTION);
  }

  private void playDealer(GameTable state) {
    Hand dealer = state.dealerHand();
    while (dealerDrawPolicy.shouldHit(dealer, handEvaluator) && !handEvaluator.isBust(dealer)) {
      if (state.shoe().isEmpty()) {
        break;
      }
      state.drawToHand(dealer);
    }
  }

  private Integer nextActingSeatIndex(GameTable state) {
    for (int i = state.activeSeatIndex() + 1; i < state.seatOrder().size(); i++) {
      if (!state.isPlayerInactive(state.seatOrder().get(i))) {
        return i;
      }
    }
    return null;
  }

  private int firstPlayerNeedingAction(GameTable state) {
    for (int i = 0; i < state.seatOrder().size(); i++) {
      if (!state.isPlayerInactive(state.seatOrder().get(i))) {
        return i;
      }
    }
    return 0;
  }

  private boolean anyPlayerNotBust(GameTable state) {
    for (String seat : state.seatOrder()) {
      if (!handEvaluator.isBust(state.playerHand(seat))) {
        return true;
      }
    }
    return false;
  }

  /**
   * True when every seated player is bust. The dealer does not draw in that case, so the UI can skip
   * slow reveal choreography.
   */
  public boolean allPlayersBust(GameTable state) {
    Objects.requireNonNull(state, "state");
    return !state.seatOrder().isEmpty() && !anyPlayerNotBust(state);
  }

  @Override
  public void resolveRound(GameTable state) {
    if (state.phase() == GamePhase.ROUND_COMPLETE) {
      return;
    }
    if (state.phase() != GamePhase.RESOLUTION) {
      throw new IllegalStateException("resolveRound requires RESOLUTION, was " + state.phase());
    }
    Hand dealer = state.dealerHand();
    boolean dealerNatural = handEvaluator.isNaturalBlackjack(dealer);
    int dealerTotal = handEvaluator.bestTotal(dealer);

    state.clearRoundResults();
    for (String seat : state.seatOrder()) {
      int bet = state.bet(seat);
      Hand ph = state.playerHand(seat);
      boolean pNat = handEvaluator.isNaturalBlackjack(ph);
      boolean pBust = handEvaluator.isBust(ph);
      int pTotal = handEvaluator.bestTotal(ph);

      BlackjackPayoutPolicy.SettlementContext ctx =
          new BlackjackPayoutPolicy.SettlementContext(
              bet, pNat, dealerNatural, pBust, pTotal, dealerTotal,
              handEvaluator.bustThreshold());
      int credit = payoutPolicy.creditAfterSettlement(ctx);

      state.addBalance(seat, credit);
      state.setRoundResult(seat, classifyOutcome(ctx, credit));
      state.setBet(seat, 0);
    }
    state.setPhase(GamePhase.ROUND_COMPLETE);
  }

  /**
   * Phase-driven computation of legal gameplay actions for a player. Each candidate action is
   * validated against the current table state so this method stays consistent with
   * {@link #validateAction} without duplicating its logic.
   */
  @Override
  public List<ActionType> availableActions(String playerId, GameTable state) {
    Objects.requireNonNull(playerId, "playerId");
    Objects.requireNonNull(state, "state");
    List<ActionType> candidates = candidateActionsForPhase(state.phase());
    List<ActionType> legal = new ArrayList<>();
    for (ActionType type : candidates) {
      GameAction probe = GameAction.of(type, playerId);
      if (validateAction(probe, state).valid()) {
        legal.add(type);
      }
    }
    return List.copyOf(legal);
  }

  private static RoundResult classifyOutcome(
      BlackjackPayoutPolicy.SettlementContext ctx, int credit) {
    int net = credit - ctx.betChips();
    if (ctx.playerBust()) {
      return new RoundResult(RoundResult.BUST, net);
    }
    if (ctx.playerNatural() && !ctx.dealerNatural()) {
      return new RoundResult(RoundResult.BLACKJACK, net);
    }
    if (credit > ctx.betChips()) {
      return new RoundResult(RoundResult.WIN, net);
    }
    if (credit == ctx.betChips()) {
      return new RoundResult(RoundResult.PUSH, net);
    }
    return new RoundResult(RoundResult.LOSE, net);
  }

  @Override
  public int minCardsForDeal(GameTable state) {
    return state.seatOrder().size() * 2 + 2;
  }

  private static List<ActionType> candidateActionsForPhase(GamePhase phase) {
    return switch (phase) {
      case PLAYING -> List.of(ActionType.HIT, ActionType.STAND, ActionType.DOUBLE_DOWN);
      case ROUND_COMPLETE -> List.of(ActionType.NEW_ROUND);
      default -> List.of();
    };
  }
}
