package oogasalad.usecases;

// ============================================================
// USE CASE FILE: Betting System (Andrew Li)
// Covers: UC-07 (Place a Bet), UC-08 (Increase/Decrease Bet),
//         UC-09 (Double Down), UC-10 (Place Insurance Bet),
//         UC-11 (Collect Winnings), UC-12 (View Bet History)
//
// APIs used:
//   - oogasalad.api.player  (BetDraftController, BetDraft, PlayerSessionController,
//                             Intent, ActionAcknowledgement, PlayerInputException)
//   - oogasalad.api.model   (GameAction, ActionType, ActionPayload, GameState, HandState,
//                             PlayerState, RoundHistoryEntry, GamePhase)
//   - oogasalad.api.engine  (GameSession, ActionProcessingResult)
//   - oogasalad.api.rules   (GameRules, ValidationResult)
//   - oogasalad.api.plugin  (EventBus, GameEvent)
// ============================================================

import oogasalad.api.engine.*;
import oogasalad.api.model.*;
import oogasalad.api.player.*;
import oogasalad.api.plugin.*;
import oogasalad.api.rules.*;

import java.util.*;

/**
 * BettingUseCase demonstrates how the player runtime, engine, and rules cooperate
 * for all bet-related interactions in a Blackjack session.
 *
 * Layout:
 *  - Inner class MockBetDraftController  → UC-07, UC-08
 *  - placeCommittedBet()                → UC-07 (final submit)
 *  - doubleDown()                       → UC-09
 *  - placeInsurance()                   → UC-10
 *  - collectWinnings()                  → UC-11
 *  - viewBetHistory()                   → UC-12
 */
public class UC_BettingSystem_AndrewLi {

    // ---------------------------------------------------------------
    // UC-07 + UC-08 – Local BetDraft controller (no engine calls yet)
    // ---------------------------------------------------------------

    /**
     * MockBetDraftController manages the pending bet amount on the UI side.
     *
     * Key design: bet changes are LOCAL until the player clicks "Deal."
     * This prevents spamming the engine with every chip click.
     * A "BET_CHANGED" event is emitted on each mutation so the HUD label
     * updates in real time (UC-08).
     */
    static class MockBetDraftController implements BetDraftController {

        private int pendingAmount = 0;
        private final EventBus eventBus;
        private static final int MIN_UI_BET = 0; // game-truth min enforced by rules

        MockBetDraftController(EventBus eventBus) {
            this.eventBus = eventBus;
        }

        /**
         * UC-07: Direct numeric entry from the bet box field.
         * Non-negative check is a UI-level guard; the rules layer does the real validation.
         */
        @Override
        public void setPendingAmount(int amount) throws PlayerInputException {
            if (amount < MIN_UI_BET)
                throw new PlayerInputException("Bet cannot be negative: " + amount);
            this.pendingAmount = amount;
            publishBetChanged(); // UC-08: real-time HUD update
        }

        /**
         * UC-08: "+" chip button click (denomination = 5, 10, 25, 100, 500).
         */
        @Override
        public void increase(int denomination) throws PlayerInputException {
            if (denomination <= 0)
                throw new PlayerInputException("Denomination must be positive");
            this.pendingAmount += denomination;
            publishBetChanged();
        }

        /**
         * UC-08: "−" chip button click – clamps at 0 so the draft can't go negative.
         */
        @Override
        public void decrease(int denomination) throws PlayerInputException {
            if (denomination <= 0)
                throw new PlayerInputException("Denomination must be positive");
            this.pendingAmount = Math.max(0, this.pendingAmount - denomination);
            publishBetChanged();
        }

        /** Snapshot read by PlayerSessionController when building the PLACE_BET action. */
        @Override
        public BetDraft snapshot() {
            int captured = pendingAmount;
            return () -> captured;
        }

        /** UC-08: Fires "BET_CHANGED" so any HUD label subscribed to the bus updates live. */
        private void publishBetChanged() {
            GameEvent event = new GameEvent() {
                @Override public String key() { return "BET_CHANGED"; }
                @Override public Map<String, Object> payload() {
                    return Map.of("pendingAmount", pendingAmount);
                }
            };
            eventBus.publish(event);
        }
    }

    // ---------------------------------------------------------------
    // UC-07 – Commit the bet: submit PLACE_BET to the engine
    // ---------------------------------------------------------------

    /**
     * Called when the player clicks "Deal" (or a dedicated "Place Bet" confirm button).
     *
     * Collaboration chain:
     *   BetDraftController.snapshot()  → reads pending amount
     *   GameAction(PLACE_BET, payload) → built here
     *   GameSession.processAction()    → engine gates turn/phase
     *   GameRules.validateAction()     → checks bet ≤ balance AND ≥ table minimum
     *   GameRules.applyAction()        → writes bet into HandState.betAmount()
     */
    public ActionAcknowledgement placeCommittedBet(
            GameSession session,
            BetDraftController betDraft,
            String playerId
    ) {
        BetDraft draft = betDraft.snapshot();
        int amount = draft.pendingAmount();

        // Build the action payload containing the bet amount.
        ActionPayload payload = new ActionPayload() {
            @Override public Optional<Integer> betAmount()       { return Optional.of(amount); }
            @Override public Optional<Integer> sideBetAmount()   { return Optional.empty(); }
            @Override public Optional<String>  targetHandId()    { return Optional.empty(); }
            @Override public Map<String, Object> rawAttributes() { return Map.of(); }
        };

        GameAction action = new GameAction() {
            @Override public String playerId()       { return playerId; }
            @Override public ActionType type()       { return ActionType.PLACE_BET; }
            @Override public ActionPayload payload() { return payload; }
        };

        // UC-07: Engine rejects if not BETTING phase or wrong player turn.
        ActionProcessingResult result = session.processAction(action);

        // Return an ActionAcknowledgement so the UI can show a toast if rejected.
        return new ActionAcknowledgement() {
            @Override public boolean accepted()              { return result.accepted(); }
            @Override public Optional<String> errorMessage() { return result.errorMessage(); }
        };
    }

    // ---------------------------------------------------------------
    // UC-09 – Double Down
    // ---------------------------------------------------------------

    /**
     * "Double Down" button click handler.
     *
     * Pre-conditions (enforced by rules):
     *   - PLAYER_TURN phase
     *   - Hand has exactly 2 cards
     *   - Player balance >= current bet amount
     *
     * Collaboration:
     *   GameSession.processAction(DOUBLE_DOWN)
     *   → GameRules.validateAction(): checks 2-card hand + balance
     *   → GameRules.applyAction():
     *        1. doubles betAmount in HandState
     *        2. draws 1 card from DRAW zone
     *        3. if bust → sets HandStatus.BUST, advance turn
     *        4. else   → sets HandStatus.STANDING, advance turn
     */
    public ActionAcknowledgement doubleDown(GameSession session, String playerId, String handId) {
        ActionPayload payload = new ActionPayload() {
            @Override public Optional<Integer> betAmount()       { return Optional.empty(); }
            @Override public Optional<Integer> sideBetAmount()   { return Optional.empty(); }
            // UC-09: targetHandId lets rules know which hand to double (supports split hands).
            @Override public Optional<String>  targetHandId()    { return Optional.of(handId); }
            @Override public Map<String, Object> rawAttributes() { return Map.of(); }
        };

        GameAction action = new GameAction() {
            @Override public String playerId()       { return playerId; }
            @Override public ActionType type()       { return ActionType.DOUBLE_DOWN; }
            @Override public ActionPayload payload() { return payload; }
        };

        ActionProcessingResult result = session.processAction(action);
        return new ActionAcknowledgement() {
            @Override public boolean accepted()               { return result.accepted(); }
            @Override public Optional<String> errorMessage()  { return result.errorMessage(); }
        };
    }

    // ---------------------------------------------------------------
    // UC-10 – Insurance side bet
    // ---------------------------------------------------------------

    /**
     * Called when the "Insurance?" dialog is confirmed.
     *
     * Pre-conditions (enforced by rules):
     *   - Dealer's face-up card is an Ace
     *   - Player has not already placed insurance this round
     *   - Side-bet amount ≤ half the player's original bet
     *
     * Collaboration:
     *   GameSession.processAction(COMMIT_INSURANCE)
     *   → GameRules.validateAction(): checks dealer upcard + side-bet limit
     *   → GameRules.applyAction():
     *        stores side-bet in PlayerState.pendingInsuranceSideBet()
     *        (settled inside resolveRound when dealer hand is checked for Blackjack)
     */
    public ActionAcknowledgement placeInsurance(
            GameSession session,
            String playerId,
            int sideBetAmount
    ) {
        ActionPayload payload = new ActionPayload() {
            @Override public Optional<Integer> betAmount()       { return Optional.empty(); }
            @Override public Optional<Integer> sideBetAmount()   { return Optional.of(sideBetAmount); }
            @Override public Optional<String>  targetHandId()    { return Optional.empty(); }
            @Override public Map<String, Object> rawAttributes() { return Map.of(); }
        };

        GameAction action = new GameAction() {
            @Override public String playerId()       { return playerId; }
            @Override public ActionType type()       { return ActionType.COMMIT_INSURANCE; }
            @Override public ActionPayload payload() { return payload; }
        };

        ActionProcessingResult result = session.processAction(action);
        return new ActionAcknowledgement() {
            @Override public boolean accepted()               { return result.accepted(); }
            @Override public Optional<String> errorMessage()  { return result.errorMessage(); }
        };
    }

    // ---------------------------------------------------------------
    // UC-11 – Collect winnings (inside BlackjackRules.resolveRound)
    // ---------------------------------------------------------------

    /**
     * This method shows what BlackjackRules.resolveRound() does internally.
     * The engine calls resolveRound() after DEALER_TURN completes.
     *
     * Collaboration:
     *   GameState.players()       → iterate all players
     *   HandState.handValue()     → compare with dealer value
     *   BalanceOperations         → apply net chip delta
     *   EventBus.publish()        → "ROUND_ENDED" carries per-player outcomes (UC-24)
     *
     * Payout table (configurable via RulesConfig):
     *   Blackjack → +1.5× bet
     *   Win       → +1× bet
     *   Push      → ±0
     *   Loss      → -1× bet
     */
    public void collectWinnings(
            GameState state,
            RulesExecutionContext ctx
    ) {
        int dealerValue = dealerHandValue(state);
        boolean dealerBust = dealerValue > 21;

        // UC-11: Iterate every player (skip dealer seat by convention: playerId = "DEALER").
        for (PlayerState player : state.players()) {
            if ("DEALER".equals(player.playerId())) continue;

            for (HandState hand : player.hands()) {
                int playerValue = hand.handValue();
                int bet = hand.betAmount();

                int delta = computeDelta(hand, playerValue, dealerValue, dealerBust, bet, ctx);

                // BalanceOperations is the safe API for touching balances (no raw setState).
                ctx.balanceOps().adjustBalance(player.playerId(), delta);

                // UC-11: Publish outcome event so HUD animates balance change.
                ctx.eventBus().publish(outcomeEvent(player.playerId(), hand.handId(), delta));
            }

            // UC-10: Settle insurance side bet.
            player.pendingInsuranceSideBet().ifPresent(sideBet -> {
                boolean dealerBlackjack = isDealerBlackjack(state);
                int insuranceDelta = dealerBlackjack ? sideBet * 2 : -sideBet;
                ctx.balanceOps().adjustBalance(player.playerId(), insuranceDelta);
            });
        }

        // UC-11 / UC-24: Signal end of round; StatisticsPlugin and UI both listen.
        ctx.eventBus().publish(new GameEvent() {
            @Override public String key() { return "ROUND_ENDED"; }
            @Override public Map<String, Object> payload() { return Map.of("round", state.roundNumber()); }
        });
    }

    // ---------------------------------------------------------------
    // UC-12 – View bet history (read-only panel)
    // ---------------------------------------------------------------

    /**
     * Called when the player opens the "History" panel.
     *
     * Collaboration:
     *   GameState.roundHistory()       → list of RoundHistoryEntry records
     *   UI reads entries and renders a table (no engine interaction needed)
     *
     * This method returns the history data; the JavaFX controller maps it to TableView rows.
     */
    public List<RoundHistoryEntry> getBetHistory(GameState state) {
        // GameState.roundHistory() is populated by resolveRound() via BalanceOperations
        // or a dedicated history-recording helper — no separate persistence call needed
        // for an in-session history panel (UC-12: "does not interrupt gameplay").
        return Collections.unmodifiableList(state.roundHistory());
    }

    // ---------------------------------------------------------------
    // Private helpers
    // ---------------------------------------------------------------

    private int dealerHandValue(GameState state) {
        return state.findZone(state.dealerHandZoneName())
                .map(zone -> zone.cards().stream()
                        .filter(CardInstance::faceUp)
                        .mapToInt(c -> (int) c.attributes().getOrDefault("blackjackValue", 0))
                        .sum())
                .orElse(0);
    }

    private int computeDelta(HandState hand, int playerValue, int dealerValue,
                             boolean dealerBust, int bet, RulesExecutionContext ctx) {
        // UC-11: Resolve per-hand outcome.
        if (hand.status() == HandStatus.BLACKJACK)   return (int)(bet * 1.5);
        if (hand.status() == HandStatus.SURRENDERED) return -(bet / 2);
        if (hand.status() == HandStatus.BUST)        return -bet;
        if (dealerBust)                               return bet;
        if (playerValue > dealerValue)                return bet;
        if (playerValue == dealerValue)               return 0; // push
        return -bet;
    }

    private boolean isDealerBlackjack(GameState state) {
        return state.findPlayer("DEALER")
                .flatMap(d -> d.hands().stream().findFirst())
                .map(h -> h.status() == HandStatus.BLACKJACK)
                .orElse(false);
    }

    private GameEvent outcomeEvent(String playerId, String handId, int delta) {
        return new GameEvent() {
            @Override public String key() { return "BET_RESOLVED"; }
            @Override public Map<String, Object> payload() {
                return Map.of("playerId", playerId, "handId", handId, "delta", delta);
            }
        };
    }
}
