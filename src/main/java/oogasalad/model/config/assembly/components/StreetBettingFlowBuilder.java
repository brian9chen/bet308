package oogasalad.model.config.assembly.components;

import java.util.List;
import java.util.Objects;
import java.util.Random;
import oogasalad.model.config.CardConfig;
import oogasalad.model.config.ActionComponents;
import oogasalad.model.config.DealComponents;
import oogasalad.model.config.FlowRuntimeDefinition;
import oogasalad.model.config.GameConfig;
import oogasalad.model.config.SettlementComponents;
import oogasalad.model.config.WinConditionComponents;
import oogasalad.model.data.Card;
import oogasalad.model.data.Deck;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.ValidationResult;
import oogasalad.model.rules.composable.ActionAvailabilitySupport;
import oogasalad.model.rules.composable.ActionCapability;
import oogasalad.model.rules.composable.BettingComponent;
import oogasalad.model.rules.composable.ComposableGameRules;
import oogasalad.model.rules.composable.DealPolicy;
import oogasalad.model.rules.composable.OutcomeModel;
import oogasalad.model.rules.composable.SettlementPolicy;
import oogasalad.model.rules.composable.WinCondition;
import oogasalad.util.JSONLoader;

/**
 * Neutral flow builder for street-based betting games.
 *
 * @author Allen Yao
 */
public final class StreetBettingFlowBuilder {

  private StreetBettingFlowBuilder() {}

  public static FlowRuntimeDefinition createFlowRuntime(
      GameConfig config,
      JSONLoader loader,
      BettingComponent bettingComponent,
      String dealComponent,
      String actionComponent) {
    Objects.requireNonNull(config, "config");
    Objects.requireNonNull(loader, "loader");
    Objects.requireNonNull(bettingComponent, "bettingComponent");
    if (config.poker() == null) {
      throw new IllegalArgumentException("Street betting flow requires a 'poker' section");
    }
    GameConfig.Poker poker = config.poker();
    String gameId = (config.gameId() != null && !config.gameId().isBlank()) ? config.gameId() : "game";
    return new FlowRuntimeDefinition(
        gameId,
        resolveDealPolicy(dealComponent, poker, loader),
        resolveActionCapability(actionComponent, poker, bettingComponent));
  }

  public static GameRules build(
      GameConfig config,
      JSONLoader loader,
      BettingComponent bettingComponent,
      String dealComponent,
      String actionComponent,
      String winConditionComponent,
      String settlementComponent) {
    FlowRuntimeDefinition flowRuntime =
        createFlowRuntime(config, loader, bettingComponent, dealComponent, actionComponent);
    return new ComposableGameRules(
        flowRuntime.gameId(),
        flowRuntime.dealPolicy(),
        flowRuntime.actionCapability(),
        resolveWinCondition(winConditionComponent),
        resolveSettlementPolicy(settlementComponent));
  }

  private record StreetRoundOutcome() implements OutcomeModel {}

  private static DealPolicy resolveDealPolicy(
      String dealComponent, GameConfig.Poker poker, JSONLoader loader) {
    return switch (dealComponent) {
      case DealComponents.POKER_STREET_DEAL -> new StreetDealPolicy(poker, loader);
      default -> throw new IllegalArgumentException("Unsupported poker deal component: " + dealComponent);
    };
  }

  private static ActionCapability resolveActionCapability(
      String actionComponent, GameConfig.Poker poker, BettingComponent bettingComponent) {
    return switch (actionComponent) {
      case ActionComponents.POKER_STREET_ACTION_FLOW -> new StreetActionCapability(poker, bettingComponent);
      default -> throw new IllegalArgumentException("Unsupported poker action component: " + actionComponent);
    };
  }

  private static WinCondition resolveWinCondition(String winConditionComponent) {
    return switch (winConditionComponent) {
      case WinConditionComponents.HAND_RANKING -> state -> new StreetRoundOutcome();
      default ->
          throw new IllegalArgumentException(
              "Unsupported poker win-condition component: " + winConditionComponent);
    };
  }

  private static SettlementPolicy resolveSettlementPolicy(
      String settlementComponent) {
    return switch (settlementComponent) {
      case SettlementComponents.POKER_POT_SETTLEMENT -> (state, ignored) -> {
        // TODO: plug hand-ranking win + pot settlement components.
      };
      default ->
          throw new IllegalArgumentException(
              "Unsupported poker settlement component: " + settlementComponent);
    };
  }

  private static final class StreetDealPolicy implements DealPolicy {
    private final GameConfig.Poker poker;
    private final JSONLoader loader;

    private StreetDealPolicy(GameConfig.Poker poker, JSONLoader loader) {
      this.poker = poker;
      this.loader = loader;
    }

    @Override
    public void setupTable(GameTable state, Random random) {
      Deck shoe = buildShoe(loader.load(poker.deckSource(), CardConfig.class), poker.numberOfDecks());
      shoe.shuffle(random);
      state.replaceShoe(shoe);
      state.clearHandsForNewRound();
      state.setPhase(GamePhase.BETTING);
    }

    @Override
    public int minCardsForDeal(GameTable state) {
      return state.seatOrder().size() * poker.holeCardCount() + poker.communityCardCount();
    }

    private static Deck buildShoe(CardConfig cardConfig, int numberOfDecks) {
      if (numberOfDecks < 1) {
        throw new IllegalArgumentException("numberOfDecks must be >= 1");
      }
      List<CardConfig.CardDefinition> defs = Objects.requireNonNull(cardConfig.cards(), "cards");
      if (defs.isEmpty()) {
        throw new IllegalArgumentException("Card config contains no cards");
      }
      java.util.ArrayList<Card> oneDeck = new java.util.ArrayList<>(defs.size());
      for (CardConfig.CardDefinition def : defs) {
        if (def == null || def.suit() == null || def.rank() == null) {
          throw new IllegalArgumentException("Card definition missing suit/rank");
        }
        String id = (def.id() == null || def.id().isBlank())
            ? def.rank() + "_of_" + def.suit()
            : def.id();
        oneDeck.add(new Card(id, def.suit(), def.rank(), def.attributes()));
      }
      java.util.ArrayList<Card> shoeCards = new java.util.ArrayList<>(oneDeck.size() * numberOfDecks);
      for (int i = 0; i < numberOfDecks; i++) {
        shoeCards.addAll(oneDeck);
      }
      return new Deck(shoeCards);
    }
  }

  private static final class StreetActionCapability implements ActionCapability {
    private final int smallBlind;
    private final int bigBlind;
    private final BettingComponent bettingComponent;

    private StreetActionCapability(GameConfig.Poker poker, BettingComponent bettingComponent) {
      this.smallBlind = poker.smallBlind();
      this.bigBlind = poker.bigBlind();
      this.bettingComponent = bettingComponent;
    }

    @Override
    public ValidationResult validateAction(GameAction action, GameTable state) {
      return switch (action.type()) {
        case PLACE_BET -> validateBet(action, state);
        case FOLD -> validateFold(state, action.playerId());
        case CALL -> validateCall(state, action.playerId());
        case RAISE -> validateRaise(action, state);
        case CHECK -> validateCheck(state, action.playerId());
        case NEW_ROUND -> validateNewRound(state);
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
        case PLACE_BET -> bettingComponent.applyWager(action, state, false);
        case FOLD -> state.markPlayerInactive(action.playerId());
        case CALL -> { }
        case RAISE -> bettingComponent.applyWager(action, state, false);
        case CHECK -> { }
        case NEW_ROUND -> {
          state.clearHandsForNewRound();
          state.setPhase(GamePhase.BETTING);
        }
        default -> throw new IllegalStateException(action.type().name());
      }
    }

    @Override
    public List<ActionType> availableActions(String playerId, GameTable state) {
      return ActionAvailabilitySupport.legalForPlayer(
          playerId, state, StreetActionCapability::candidateActionsForPhase, this::validateAction);
    }

    private ValidationResult validateBet(GameAction action, GameTable state) {
      if (state.phase() != GamePhase.BETTING) {
        return ValidationResult.invalid("Bets only during BETTING");
      }
      return bettingComponent.validateWager(action, state, Math.max(1, smallBlind), Integer.MAX_VALUE, false);
    }

    private static ValidationResult validateFold(GameTable state, String playerId) {
      return validateTurnAction(state, playerId, "Cannot fold outside a betting round");
    }

    private static ValidationResult validateCall(GameTable state, String playerId) {
      return validateTurnAction(state, playerId, "Cannot call outside a betting round");
    }

    private ValidationResult validateRaise(GameAction action, GameTable state) {
      ValidationResult turn = validateTurnAction(state, action.playerId(), "Cannot raise outside a betting round");
      if (!turn.valid()) {
        return turn;
      }
      return bettingComponent.validateWager(action, state, Math.max(1, bigBlind), Integer.MAX_VALUE, false);
    }

    private static ValidationResult validateCheck(GameTable state, String playerId) {
      return validateTurnAction(state, playerId, "Cannot check outside a betting round");
    }

    private static ValidationResult validateNewRound(GameTable state) {
      return state.phase() == GamePhase.ROUND_COMPLETE
          ? ValidationResult.ok()
          : ValidationResult.invalid("NEW_ROUND only after round completes");
    }

    private static ValidationResult validateTurnAction(GameTable state, String playerId, String phaseMessage) {
      if (!isPlayerActionPhase(state.phase())) {
        return ValidationResult.invalid(phaseMessage);
      }
      if (!playerId.equals(state.activePlayerId())) {
        return ValidationResult.invalid("Not this player's turn");
      }
      return ValidationResult.ok();
    }

    private static boolean isPlayerActionPhase(GamePhase phase) {
      return phase == GamePhase.PRE_FLOP
          || phase == GamePhase.FLOP
          || phase == GamePhase.TURN
          || phase == GamePhase.RIVER;
    }

    private static List<ActionType> candidateActionsForPhase(GamePhase phase) {
      if (isPlayerActionPhase(phase)) {
        return List.of(ActionType.FOLD, ActionType.CALL, ActionType.RAISE, ActionType.CHECK);
      }
      if (phase == GamePhase.ROUND_COMPLETE) {
        return List.of(ActionType.NEW_ROUND);
      }
      return List.of();
    }
  }
}
