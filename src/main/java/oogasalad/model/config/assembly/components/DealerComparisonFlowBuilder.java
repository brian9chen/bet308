package oogasalad.model.config.assembly.components;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import oogasalad.model.config.ActionComponents;
import oogasalad.model.config.BlackjackRuleConfig;
import oogasalad.model.config.DealComponents;
import oogasalad.model.config.FlowRuntimeDefinition;
import oogasalad.model.config.SettlementComponents;
import oogasalad.model.config.WinConditionComponents;
import oogasalad.model.data.Deck;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.RoundResult;
import oogasalad.model.rules.ValidationResult;
import oogasalad.model.rules.blackjack.BlackjackHandEvaluator;
import oogasalad.model.rules.blackjack.BlackjackPayoutPolicy;
import oogasalad.model.rules.blackjack.DealerDrawPolicy;
import oogasalad.model.rules.blackjack.HandTotalRules;
import oogasalad.model.rules.composable.ActionAvailabilitySupport;
import oogasalad.model.rules.composable.ActionCapability;
import oogasalad.model.rules.composable.BettingComponent;
import oogasalad.model.rules.composable.ComposableGameRules;
import oogasalad.model.rules.composable.DealPolicy;
import oogasalad.model.rules.composable.OutcomeModel;
import oogasalad.model.rules.composable.SettlementPolicy;
import oogasalad.model.rules.composable.TurnOrderSupport;
import oogasalad.model.rules.composable.WinCondition;
import oogasalad.model.rules.dealing.InitialDealStrategy;
import oogasalad.model.rules.dealing.RoundRobinInitialDeal;
import oogasalad.model.rules.cards.StandardPlayingCards;

/**
 * Neutral flow builder for dealer-vs-player total comparison games.
 *
 * @author Allen Yao
 */
public final class DealerComparisonFlowBuilder {

  private DealerComparisonFlowBuilder() {}

  public static FlowRuntimeDefinition createFlowRuntime(
      BlackjackRuleConfig config,
      BettingComponent bettingComponent,
      String dealComponent,
      String actionComponent) {
    Objects.requireNonNull(config, "config");
    Objects.requireNonNull(bettingComponent, "bettingComponent");
    BlackjackHandEvaluator evaluator =
        new BlackjackHandEvaluator(
            config.bustThreshold(), config.handTotalRules(), config.naturalHandCardCount());
    Runtime runtime = new Runtime(config, evaluator, bettingComponent);
    return new FlowRuntimeDefinition(
        config.gameId(),
        resolveDealPolicy(dealComponent, runtime),
        resolveActionCapability(actionComponent, runtime));
  }

  public static GameRules build(
      BlackjackRuleConfig config,
      BettingComponent bettingComponent,
      String dealComponent,
      String actionComponent,
      String winConditionComponent,
      String settlementComponent) {
    FlowRuntimeDefinition flowRuntime =
        createFlowRuntime(config, bettingComponent, dealComponent, actionComponent);
    Runtime runtime =
        new Runtime(
            config,
            new BlackjackHandEvaluator(
                config.bustThreshold(), config.handTotalRules(), config.naturalHandCardCount()),
            bettingComponent);
    return new ComposableGameRules(
        flowRuntime.gameId(),
        flowRuntime.dealPolicy(),
        flowRuntime.actionCapability(),
        resolveWinCondition(winConditionComponent, runtime),
        resolveSettlementPolicy(settlementComponent, runtime));
  }

  public static GameRules buildDefault(BettingComponent bettingComponent) {
    HandTotalRules handTotalRules =
        HandTotalRules.builder()
            .put("Ace", 1, 11)
            .put("Jack", 10)
            .put("Queen", 10)
            .put("King", 10)
            .build();
    BlackjackRuleConfig config =
        new BlackjackRuleConfig(
            "blackjack",
            10,
            500,
            handTotalRules,
            () -> new Deck(StandardPlayingCards.singleDeckOrdered()),
            Deck::shuffle,
            new RoundRobinInitialDeal(2),
            (dealerHand, evaluator) -> evaluator.bestTotal(dealerHand) < 17,
            DealerComparisonFlowBuilder::defaultPayoutCredit,
            21,
            2,
            2,
            2);
    return build(
        config,
        bettingComponent,
        DealComponents.BLACKJACK_DEAL,
        ActionComponents.BLACKJACK_ACTION_FLOW,
        WinConditionComponents.DEALER_TOTAL_COMPARISON,
        SettlementComponents.BLACKJACK_PAYOUT);
  }

  private static DealPolicy resolveDealPolicy(String dealComponent, Runtime runtime) {
    return switch (dealComponent) {
      case DealComponents.BLACKJACK_DEAL -> new ComparisonDealPolicy(runtime);
      default -> throw new IllegalArgumentException("Unsupported blackjack deal component: " + dealComponent);
    };
  }

  private static ActionCapability resolveActionCapability(String actionComponent, Runtime runtime) {
    return switch (actionComponent) {
      case ActionComponents.BLACKJACK_ACTION_FLOW -> new ComparisonActionCapability(runtime);
      default ->
          throw new IllegalArgumentException("Unsupported blackjack action component: " + actionComponent);
    };
  }

  private static WinCondition resolveWinCondition(
      String winConditionComponent, Runtime runtime) {
    return switch (winConditionComponent) {
      case WinConditionComponents.DEALER_TOTAL_COMPARISON -> new ComparisonWinCondition(runtime);
      default ->
          throw new IllegalArgumentException(
              "Unsupported blackjack win-condition component: " + winConditionComponent);
    };
  }

  private static SettlementPolicy resolveSettlementPolicy(
      String settlementComponent, Runtime runtime) {
    return switch (settlementComponent) {
      case SettlementComponents.BLACKJACK_PAYOUT -> new ComparisonSettlementPolicy(runtime);
      default ->
          throw new IllegalArgumentException(
              "Unsupported blackjack settlement component: " + settlementComponent);
    };
  }

  private static int defaultPayoutCredit(BlackjackPayoutPolicy.SettlementContext context) {
    int bet = context.betChips();
    if (context.playerBust()) {
      return 0;
    }
    if (context.playerNatural() && !context.dealerNatural()) {
      return bet * 5 / 2;
    }
    boolean dealerBust = context.dealerTotal() > context.bustThreshold();
    if (dealerBust || context.playerTotal() > context.dealerTotal()) {
      return bet * 2;
    }
    if (context.playerTotal() == context.dealerTotal()) {
      return bet;
    }
    return 0;
  }

  private static final class Runtime {
    private final int tableMinBet;
    private final int tableMaxBet;
    private final BlackjackHandEvaluator handEvaluator;
    private final oogasalad.model.rules.blackjack.DeckFactory deckFactory;
    private final oogasalad.model.rules.blackjack.ShuffleStrategy shuffleStrategy;
    private final InitialDealStrategy initialDealStrategy;
    private final DealerDrawPolicy dealerDrawPolicy;
    private final BlackjackPayoutPolicy payoutPolicy;
    private final BettingComponent bettingComponent;
    private final int doubleDownHandSize;
    private final int doubleDownStakeMultiplier;
    private final Set<String> initialBetPlayers = new HashSet<>();

    private Runtime(
        BlackjackRuleConfig config,
        BlackjackHandEvaluator handEvaluator,
        BettingComponent bettingComponent) {
      this.tableMinBet = config.tableMinBet();
      this.tableMaxBet = config.tableMaxBet();
      this.handEvaluator = handEvaluator;
      this.deckFactory = config.deckFactory();
      this.shuffleStrategy = config.shuffleStrategy();
      this.initialDealStrategy = config.initialDealStrategy();
      this.dealerDrawPolicy = config.dealerDrawPolicy();
      this.payoutPolicy = config.payoutPolicy();
      this.bettingComponent = bettingComponent;
      this.doubleDownHandSize = config.doubleDownHandSize();
      this.doubleDownStakeMultiplier = config.doubleDownStakeMultiplier();
    }
  }

  private static final class ComparisonDealPolicy implements DealPolicy {
    private final Runtime runtime;

    private ComparisonDealPolicy(Runtime runtime) {
      this.runtime = runtime;
    }

    @Override
    public void setupTable(GameTable state, Random random) {
      var deck = runtime.deckFactory.createDeck();
      runtime.shuffleStrategy.shuffle(deck, random);
      state.replaceShoe(deck);
      state.clearHandsForNewRound();
      state.setPhase(GamePhase.BETTING);
      runtime.initialBetPlayers.clear();
    }

    @Override
    public int minCardsForDeal(GameTable state) {
      return state.seatOrder().size() * 2 + 2;
    }
  }

  private static final class ComparisonActionCapability implements ActionCapability {
    private final Runtime runtime;

    private ComparisonActionCapability(Runtime runtime) {
      this.runtime = runtime;
    }

    @Override
    public ValidationResult validateAction(GameAction action, GameTable state) {
      String playerId = action.playerId();
      return switch (action.type()) {
        case PLACE_BET -> validatePlaceBet(action, state);
        case DEAL -> validateDeal(state);
        case HIT -> validateHit(state, playerId);
        case STAND -> validateStand(state, playerId);
        case DOUBLE_DOWN -> validateDouble(state, playerId);
        case NEW_ROUND -> validateNewRound(state, playerId);
        default -> ValidationResult.invalid("Unsupported action: " + action.type());
      };
    }

    @Override
    public void applyAction(GameAction action, GameTable state) {
      ValidationResult validation = validateAction(action, state);
      if (!validation.valid()) {
        throw new IllegalStateException(validation.message().orElse("invalid"));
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

    @Override
    public List<ActionType> availableActions(String playerId, GameTable state) {
      return ActionAvailabilitySupport.legalForPlayer(
          playerId, state, ComparisonActionCapability::candidateActionsForPhase, this::validateAction);
    }

    private ValidationResult validatePlaceBet(GameAction action, GameTable state) {
      if (state.phase() != GamePhase.BETTING || state.betsLocked()) {
        return ValidationResult.invalid("Bets only during open BETTING");
      }
      return runtime.bettingComponent.validateWager(
          action, state, runtime.tableMinBet, runtime.tableMaxBet, true);
    }

    private ValidationResult validateDeal(GameTable state) {
      if (state.phase() != GamePhase.BETTING) {
        return ValidationResult.invalid("DEAL only from BETTING");
      }
      for (String seat : state.seatOrder()) {
        int bet = state.bet(seat);
        if (bet < runtime.tableMinBet || bet > runtime.tableMaxBet) {
          return ValidationResult.invalid("Every player must place a valid bet before DEAL");
        }
      }
      int needed = runtime.initialDealStrategy.cardsRequiredForInitialDeal(state.seatOrder().size());
      if (state.shoe().size() < needed) {
        return ValidationResult.invalid("Shoe is exhausted");
      }
      return ValidationResult.ok();
    }

    private ValidationResult validateHit(GameTable state, String playerId) {
      if (state.phase() != GamePhase.PLAYING || !playerId.equals(state.activePlayerId())
          || state.isPlayerInactive(playerId) || state.shoe().isEmpty()) {
        return ValidationResult.invalid("HIT not allowed");
      }
      Hand hand = state.playerHand(playerId);
      if (runtime.handEvaluator.isBust(hand)
          || runtime.handEvaluator.bestTotal(hand) >= runtime.handEvaluator.bustThreshold()) {
        return ValidationResult.invalid("Cannot hit this hand");
      }
      return ValidationResult.ok();
    }

    private ValidationResult validateStand(GameTable state, String playerId) {
      if (state.phase() != GamePhase.PLAYING
          || !playerId.equals(state.activePlayerId())
          || state.isPlayerInactive(playerId)) {
        return ValidationResult.invalid("STAND not allowed");
      }
      return ValidationResult.ok();
    }

    private ValidationResult validateDouble(GameTable state, String playerId) {
      if (state.phase() != GamePhase.PLAYING
          || !playerId.equals(state.activePlayerId())
          || state.isPlayerInactive(playerId)
          || state.playerHand(playerId).size() != runtime.doubleDownHandSize
          || state.balance(playerId) < state.bet(playerId)
          || state.shoe().isEmpty()) {
        return ValidationResult.invalid("DOUBLE not allowed");
      }
      return ValidationResult.ok();
    }

    private static ValidationResult validateNewRound(GameTable state, String playerId) {
      if (state.phase() != GamePhase.ROUND_COMPLETE || !state.seatOrder().contains(playerId)) {
        return ValidationResult.invalid("NEW_ROUND not allowed");
      }
      return ValidationResult.ok();
    }

    private void applyPlaceBet(GameAction action, GameTable state) {
      runtime.bettingComponent.applyWager(action, state, true);
      runtime.initialBetPlayers.add(action.playerId());
      if (runtime.initialBetPlayers.containsAll(state.seatOrder())) {
        applyDeal(state);
        runtime.initialBetPlayers.clear();
      }
    }

    private void applyDeal(GameTable state) {
      state.setBetsLocked(true);
      runtime.initialDealStrategy.dealInitialHands(state);
      Hand dealer = state.dealerHand();
      boolean dealerNatural = runtime.handEvaluator.isNaturalBlackjack(dealer);
      for (String seat : state.seatOrder()) {
        if (runtime.handEvaluator.isNaturalBlackjack(state.playerHand(seat))) {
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
      boolean anyNonNatural = state.seatOrder().stream()
          .anyMatch(seat -> !runtime.handEvaluator.isNaturalBlackjack(state.playerHand(seat)));
      if (!anyNonNatural) {
        state.setPhase(GamePhase.RESOLUTION);
        return;
      }
      state.setPhase(GamePhase.PLAYING);
      state.setActiveSeatIndex(
          TurnOrderSupport.firstMatchingSeatIndex(state, seat -> !state.isPlayerInactive(seat)));
    }

    private void applyHit(GameTable state, String playerId) {
      state.drawToHand(state.playerHand(playerId));
      Hand hand = state.playerHand(playerId);
      if (runtime.handEvaluator.isBust(hand)
          || runtime.handEvaluator.bestTotal(hand) == runtime.handEvaluator.bustThreshold()) {
        state.markPlayerInactive(playerId);
        advanceAfterPlayer(state);
      }
    }

    private void applyStand(GameTable state, String playerId) {
      state.markPlayerInactive(playerId);
      advanceAfterPlayer(state);
    }

    private void applyDouble(GameTable state, String playerId) {
      int extra = state.bet(playerId);
      state.addBalance(playerId, -extra);
      state.setBet(playerId, extra * runtime.doubleDownStakeMultiplier);
      state.drawToHand(state.playerHand(playerId));
      state.markPlayerInactive(playerId);
      advanceAfterPlayer(state);
    }

    private void applyNewRound(GameTable state) {
      state.clearHandsForNewRound();
      state.setPhase(GamePhase.BETTING);
      runtime.initialBetPlayers.clear();
    }

    private void advanceAfterPlayer(GameTable state) {
      if (state.phase() != GamePhase.PLAYING) {
        return;
      }
      Integer next = TurnOrderSupport.nextMatchingSeatIndex(
          state, state.activeSeatIndex(), seat -> !state.isPlayerInactive(seat));
      if (next == null) {
        finishPlayerPhase(state);
      } else {
        state.setActiveSeatIndex(next);
      }
    }

    private void finishPlayerPhase(GameTable state) {
      boolean anyPlayerNotBust = state.seatOrder().stream()
          .anyMatch(seat -> !runtime.handEvaluator.isBust(state.playerHand(seat)));
      if (anyPlayerNotBust) {
        playDealer(state);
      }
      state.setPhase(GamePhase.RESOLUTION);
    }

    private void playDealer(GameTable state) {
      Hand dealer = state.dealerHand();
      while (runtime.dealerDrawPolicy.shouldHit(dealer, runtime.handEvaluator)
          && !runtime.handEvaluator.isBust(dealer)
          && !state.shoe().isEmpty()) {
        state.drawToHand(dealer);
      }
    }

    private static List<ActionType> candidateActionsForPhase(GamePhase phase) {
      return switch (phase) {
        case PLAYING -> List.of(ActionType.HIT, ActionType.STAND, ActionType.DOUBLE_DOWN);
        case ROUND_COMPLETE -> List.of(ActionType.NEW_ROUND);
        default -> List.of();
      };
    }
  }

  private static final class ComparisonWinCondition implements WinCondition {
    private final Runtime runtime;

    private ComparisonWinCondition(Runtime runtime) {
      this.runtime = runtime;
    }

    @Override
    public OutcomeModel evaluate(GameTable state) {
      Hand dealer = state.dealerHand();
      boolean dealerNatural = runtime.handEvaluator.isNaturalBlackjack(dealer);
      int dealerTotal = runtime.handEvaluator.bestTotal(dealer);
      List<PlayerSettlement> players = new ArrayList<>();
      for (String seat : state.seatOrder()) {
        Hand hand = state.playerHand(seat);
        BlackjackPayoutPolicy.SettlementContext context =
            new BlackjackPayoutPolicy.SettlementContext(
                state.bet(seat),
                runtime.handEvaluator.isNaturalBlackjack(hand),
                dealerNatural,
                runtime.handEvaluator.isBust(hand),
                runtime.handEvaluator.bestTotal(hand),
                dealerTotal,
                runtime.handEvaluator.bustThreshold());
        players.add(new PlayerSettlement(seat, context));
      }
      return new RoundOutcome(players);
    }
  }

  private static final class ComparisonSettlementPolicy implements SettlementPolicy {
    private final Runtime runtime;

    private ComparisonSettlementPolicy(Runtime runtime) {
      this.runtime = runtime;
    }

    @Override
    public void settle(GameTable state, OutcomeModel outcome) {
      if (!(outcome instanceof RoundOutcome comparisonOutcome)) {
        throw new IllegalArgumentException("Expected RoundOutcome");
      }
      state.clearRoundResults();
      for (PlayerSettlement player : comparisonOutcome.playerSettlements()) {
        int credit = runtime.payoutPolicy.creditAfterSettlement(player.context());
        state.addBalance(player.playerId(), credit);
        state.setRoundResult(player.playerId(), classifyOutcome(player.context(), credit));
        state.setBet(player.playerId(), 0);
      }
    }

    private RoundResult classifyOutcome(BlackjackPayoutPolicy.SettlementContext context, int credit) {
      int net = credit - context.betChips();
      if (context.playerBust()) {
        return new RoundResult(RoundResult.BUST, net);
      }
      if (context.playerNatural() && !context.dealerNatural()) {
        return new RoundResult(RoundResult.BLACKJACK, net);
      }
      if (credit > context.betChips()) {
        return new RoundResult(RoundResult.WIN, net);
      }
      if (credit == context.betChips()) {
        return new RoundResult(RoundResult.PUSH, net);
      }
      return new RoundResult(RoundResult.LOSE, net);
    }
  }

  private record PlayerSettlement(String playerId, BlackjackPayoutPolicy.SettlementContext context) {}

  private record RoundOutcome(List<PlayerSettlement> playerSettlements) implements OutcomeModel {}
}
