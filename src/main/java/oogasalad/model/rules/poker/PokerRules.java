package oogasalad.model.rules.poker;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.ValidationResult;

/**
 * Texas Hold'em poker rules skeleton. Implements the {@link GameRules} contract so the engine can
 * drive a poker session once the logic is fleshed out.
 *
 * <p>Game flow: BETTING (blinds) -> PRE_FLOP (hole cards dealt, betting round) -> FLOP (3
 * community cards, betting) -> TURN (1 card, betting) -> RIVER (1 card, betting) -> SHOWDOWN ->
 * ROUND_COMPLETE.
 *
 * <p>Community cards are stored in the dealer hand slot on {@link GameTable}.
 *
 * @author Brian Chen
 */
public final class PokerRules implements GameRules {

  private final String gameId;
  private final int smallBlind;
  private final int bigBlind;
  private final int holeCardCount;
  private final int communityCardCount;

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
  }

  @Override
  public String gameId() {
    return gameId;
  }

  @Override
  public void setupTable(GameTable state, Random random) {
    Objects.requireNonNull(state, "state");
    Objects.requireNonNull(random, "random");
    // TODO: build and shuffle shoe, clear hands, post blinds, set phase to BETTING
    state.clearHandsForNewRound();
    state.setPhase(GamePhase.BETTING);
  }

  @Override
  public ValidationResult validateAction(GameAction action, GameTable state) {
    Objects.requireNonNull(action, "action");
    Objects.requireNonNull(state, "state");
    return switch (action.type()) {
      case PLACE_BET -> validateBet(action, state);
      case FOLD -> validateFold(state, action.playerId());
      case CALL -> validateCall(state, action.playerId());
      case RAISE -> validateRaise(action, state);
      case CHECK -> validateCheck(state, action.playerId());
      case NEW_ROUND -> validateNewRound(state, action.playerId());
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
      case PLACE_BET -> applyBet(action, state);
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
    // TODO: evaluate hands, determine winner(s), distribute pot, set ROUND_COMPLETE
    state.setPhase(GamePhase.ROUND_COMPLETE);
  }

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

  @Override
  public int minCardsForDeal(GameTable state) {
    int players = state.seatOrder().size();
    return players * holeCardCount + communityCardCount;
  }

  // --- Validation stubs ---

  private ValidationResult validateBet(GameAction action, GameTable state) {
    if (state.phase() != GamePhase.BETTING) {
      return ValidationResult.invalid("Bets only during BETTING");
    }
    // TODO: validate blind posting and bet amounts
    return ValidationResult.ok();
  }

  private ValidationResult validateFold(GameTable state, String playerId) {
    if (!isPlayerActionPhase(state.phase())) {
      return ValidationResult.invalid("Cannot fold outside a betting round");
    }
    if (!playerId.equals(state.activePlayerId())) {
      return ValidationResult.invalid("Not this player's turn");
    }
    return ValidationResult.ok();
  }

  private ValidationResult validateCall(GameTable state, String playerId) {
    if (!isPlayerActionPhase(state.phase())) {
      return ValidationResult.invalid("Cannot call outside a betting round");
    }
    if (!playerId.equals(state.activePlayerId())) {
      return ValidationResult.invalid("Not this player's turn");
    }
    // TODO: check sufficient balance
    return ValidationResult.ok();
  }

  private ValidationResult validateRaise(GameAction action, GameTable state) {
    if (!isPlayerActionPhase(state.phase())) {
      return ValidationResult.invalid("Cannot raise outside a betting round");
    }
    if (!action.playerId().equals(state.activePlayerId())) {
      return ValidationResult.invalid("Not this player's turn");
    }
    // TODO: validate raise amount vs min raise and balance
    return ValidationResult.ok();
  }

  private ValidationResult validateCheck(GameTable state, String playerId) {
    if (!isPlayerActionPhase(state.phase())) {
      return ValidationResult.invalid("Cannot check outside a betting round");
    }
    if (!playerId.equals(state.activePlayerId())) {
      return ValidationResult.invalid("Not this player's turn");
    }
    // TODO: check that there's no outstanding bet to match
    return ValidationResult.ok();
  }

  private ValidationResult validateNewRound(GameTable state, String playerId) {
    if (state.phase() != GamePhase.ROUND_COMPLETE) {
      return ValidationResult.invalid("NEW_ROUND only after round completes");
    }
    return ValidationResult.ok();
  }

  // --- Apply stubs ---

  private void applyBet(GameAction action, GameTable state) {
    // TODO: post blinds, debit balance
  }

  private void applyFold(GameTable state, String playerId) {
    state.markPlayerInactive(playerId);
    // TODO: advance turn, check if only one player remains
  }

  private void applyCall(GameTable state, String playerId) {
    // TODO: match current bet, advance turn
  }

  private void applyRaise(GameAction action, GameTable state) {
    // TODO: increase bet, reset action to other players
  }

  private void applyCheck(GameTable state, String playerId) {
    // TODO: advance turn
  }

  private void applyNewRound(GameTable state) {
    state.clearHandsForNewRound();
    state.setPhase(GamePhase.BETTING);
  }

  // --- Helpers ---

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
