package oogasalad.model.config.assembly.components;

import java.util.List;
import java.util.Objects;
import oogasalad.model.config.ActionComponents;
import oogasalad.model.config.DealComponents;
import oogasalad.model.config.FlowRuntimeDefinition;
import oogasalad.model.config.SettlementComponents;
import oogasalad.model.config.WinConditionComponents;
import oogasalad.model.data.Card;
import oogasalad.model.data.Deck;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.RoundResult;
import oogasalad.model.rules.ValidationResult;
import oogasalad.model.rules.cards.StandardPlayingCards;
import oogasalad.model.rules.composable.ActionAvailabilitySupport;
import oogasalad.model.rules.composable.ActionCapability;
import oogasalad.model.rules.composable.ComposableGameRules;
import oogasalad.model.rules.composable.DealPolicy;
import oogasalad.model.rules.composable.OutcomeModel;
import oogasalad.model.rules.composable.SettlementPolicy;
import oogasalad.model.rules.composable.TurnOrderSupport;
import oogasalad.model.rules.composable.WinCondition;

/**
 * Neutral flow builder for empty-hand race games.
 *
 * @author Allen Yao
 */
public final class EmptyHandRaceFlowBuilder {

  private static final int INITIAL_HAND_SIZE = 7;

  private EmptyHandRaceFlowBuilder() {}

  public static FlowRuntimeDefinition createFlowRuntime(
      String gameId,
      String dealComponent,
      String actionComponent) {
    String resolvedId = (gameId == null || gameId.isBlank()) ? "game" : gameId;
    return new FlowRuntimeDefinition(
        resolvedId,
        resolveDealPolicy(dealComponent),
        resolveActionCapability(actionComponent));
  }

  public static GameRules build(
      String gameId,
      String dealComponent,
      String actionComponent,
      String winConditionComponent,
      String settlementComponent) {
    FlowRuntimeDefinition flowRuntime = createFlowRuntime(gameId, dealComponent, actionComponent);
    return new ComposableGameRules(
        flowRuntime.gameId(),
        flowRuntime.dealPolicy(),
        flowRuntime.actionCapability(),
        resolveWinCondition(winConditionComponent),
        resolveSettlementPolicy(settlementComponent));
  }

  private static DealPolicy resolveDealPolicy(String dealComponent) {
    return switch (dealComponent) {
      case DealComponents.UNO_RACE_DEAL -> new RaceDealPolicy();
      default -> throw new IllegalArgumentException("Unsupported uno deal component: " + dealComponent);
    };
  }

  private static ActionCapability resolveActionCapability(String actionComponent) {
    return switch (actionComponent) {
      case ActionComponents.UNO_RACE_ACTION_FLOW -> new RaceActionCapability();
      default -> throw new IllegalArgumentException("Unsupported uno action component: " + actionComponent);
    };
  }

  private static WinCondition resolveWinCondition(String winConditionComponent) {
    return switch (winConditionComponent) {
      case WinConditionComponents.EMPTY_HAND -> new RaceWinCondition();
      default ->
          throw new IllegalArgumentException(
              "Unsupported uno win-condition component: " + winConditionComponent);
    };
  }

  private static SettlementPolicy resolveSettlementPolicy(String settlementComponent) {
    return switch (settlementComponent) {
      case SettlementComponents.ZERO_SUM_SCORE -> new RaceSettlementPolicy();
      default ->
          throw new IllegalArgumentException(
              "Unsupported uno settlement component: " + settlementComponent);
    };
  }

  private static final class RaceDealPolicy implements DealPolicy {
    @Override
    public void setupTable(GameTable state, java.util.Random random) {
      Objects.requireNonNull(state, "state");
      Objects.requireNonNull(random, "random");
      Deck deck = new Deck(StandardPlayingCards.singleDeckOrdered());
      deck.shuffle(random);
      state.replaceShoe(deck);
      state.clearHandsForNewRound();
      for (int pass = 0; pass < INITIAL_HAND_SIZE; pass++) {
        for (String seat : state.seatOrder()) {
          if (!state.shoe().isEmpty()) {
            state.drawToHand(state.playerHand(seat));
          }
        }
      }
      state.setPhase(GamePhase.PLAYING);
      state.setActiveSeatIndex(0);
    }

    @Override
    public int minCardsForDeal(GameTable state) {
      return state.seatOrder().size() * INITIAL_HAND_SIZE;
    }
  }

  private static final class RaceActionCapability implements ActionCapability {
    @Override
    public ValidationResult validateAction(GameAction action, GameTable state) {
      Objects.requireNonNull(action, "action");
      Objects.requireNonNull(state, "state");
      return switch (action.type()) {
        case DRAW_CARD -> validateDraw(action.playerId(), state);
        case PLAY_CARD -> validatePlay(action, state);
        case CALL_UNO -> validateCallUno(action.playerId(), state);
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
        case DRAW_CARD -> {
          state.drawToHand(state.playerHand(action.playerId()));
          advanceTurn(state);
        }
        case PLAY_CARD -> {
          removeCardById(state.playerHand(action.playerId()), action.cardId().orElseThrow());
          if (state.playerHand(action.playerId()).isEmpty()) {
            state.setPhase(GamePhase.RESOLUTION);
          } else {
            advanceTurn(state);
          }
        }
        case CALL_UNO -> { }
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
          playerId, state, RaceActionCapability::candidateActionsForPhase, this::validateAction);
    }

    private static ValidationResult validateDraw(String playerId, GameTable state) {
      if (state.phase() != GamePhase.PLAYING || !playerId.equals(state.activePlayerId()) || state.shoe().isEmpty()) {
        return ValidationResult.invalid("DRAW_CARD not allowed");
      }
      return ValidationResult.ok();
    }

    private static ValidationResult validatePlay(GameAction action, GameTable state) {
      if (state.phase() != GamePhase.PLAYING || !action.playerId().equals(state.activePlayerId())) {
        return ValidationResult.invalid("PLAY_CARD not allowed");
      }
      String cardId = action.cardId().orElse(null);
      if (cardId == null || cardId.isBlank() || !hasCardId(state.playerHand(action.playerId()), cardId)) {
        return ValidationResult.invalid("PLAY_CARD requires held card id");
      }
      return ValidationResult.ok();
    }

    private static ValidationResult validateCallUno(String playerId, GameTable state) {
      if (state.phase() != GamePhase.PLAYING
          || !playerId.equals(state.activePlayerId())
          || state.playerHand(playerId).size() != 2) {
        return ValidationResult.invalid("CALL_UNO not allowed");
      }
      return ValidationResult.ok();
    }

    private static ValidationResult validateNewRound(GameTable state) {
      return state.phase() == GamePhase.ROUND_COMPLETE
          ? ValidationResult.ok()
          : ValidationResult.invalid("NEW_ROUND only after round completes");
    }

    private static void advanceTurn(GameTable state) {
      Integer next =
          TurnOrderSupport.nextMatchingSeatIndex(state, state.activeSeatIndex(), seat -> true);
      state.setActiveSeatIndex(next == null ? 0 : next);
    }

    private static boolean hasCardId(Hand hand, String cardId) {
      for (Card card : hand) {
        if (cardId.equals(card.getId())) {
          return true;
        }
      }
      return false;
    }

    private static void removeCardById(Hand hand, String cardId) {
      for (int i = 0; i < hand.size(); i++) {
        if (cardId.equals(hand.getCard(i).getId())) {
          hand.removeCardAt(i);
          return;
        }
      }
      throw new IllegalStateException("Card not found: " + cardId);
    }

    private static List<ActionType> candidateActionsForPhase(GamePhase phase) {
      return switch (phase) {
        case PLAYING -> List.of(ActionType.PLAY_CARD, ActionType.DRAW_CARD, ActionType.CALL_UNO);
        case ROUND_COMPLETE -> List.of(ActionType.NEW_ROUND);
        default -> List.of();
      };
    }
  }

  private record RaceOutcome(String winnerId) implements OutcomeModel {}

  private static final class RaceWinCondition implements WinCondition {
    @Override
    public OutcomeModel evaluate(GameTable state) {
      for (String seat : state.seatOrder()) {
        if (state.playerHand(seat).isEmpty()) {
          return new RaceOutcome(seat);
        }
      }
      return new RaceOutcome(state.activePlayerId());
    }
  }

  private static final class RaceSettlementPolicy implements SettlementPolicy {
    @Override
    public void settle(GameTable state, OutcomeModel outcome) {
      if (!(outcome instanceof RaceOutcome raceOutcome)) {
        throw new IllegalArgumentException("Expected RaceOutcome");
      }
      state.clearRoundResults();
      for (String seat : state.seatOrder()) {
        state.setRoundResult(
            seat,
            new RoundResult(seat.equals(raceOutcome.winnerId()) ? RoundResult.WIN : RoundResult.LOSE, 0));
        state.setBet(seat, 0);
      }
    }
  }
}
