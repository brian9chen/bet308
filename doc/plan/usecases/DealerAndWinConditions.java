package oogasalad.usecases;

// ============================================================
// USE CASE FILE: Dealer Logic & Win Conditions (Brian Chen)
// Covers: UC-19 (Reveal Hole Card), UC-20 (Dealer Draws to 17),
//         UC-21 (Detect Blackjack), UC-22 (Resolve Bust),
//         UC-23 (Push Resolution), UC-24 (End-of-Round Summary)
//
// APIs used:
//   - oogasalad.api.model   (GameState, GamePhase, HandState, HandStatus,
//                             CardInstance, ZoneState, PlayerState,
//                             RoundHistoryEntry, OutcomeType)
//   - oogasalad.api.rules   (GameRules, RulesExecutionContext, RulesConfig,
//                             CardOperations, BalanceOperations)
//   - oogasalad.api.engine  (GameSession, ActionProcessingResult)
//   - oogasalad.api.plugin  (EventBus, GameEvent)
//   - oogasalad.api.ui      (TableUiAdapter, AnimationController, CardView)
// ============================================================

import oogasalad.api.engine.*;
import oogasalad.api.model.*;
import oogasalad.api.plugin.*;
import oogasalad.api.rules.*;
import oogasalad.api.ui.rendering.*;

import java.util.*;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * DealerAndWinConditions shows how BlackjackRules.resolveRound() and the UI
 * cooperate to run the DEALER_TURN and then settle all bets.
 *
 * In the real project this logic lives inside:
 *  - BlackjackRules.applyAction(DEAL / DEALER_DRAW)  → UC-19, UC-20
 *  - BlackjackRules.resolveRound()                   → UC-21, UC-22, UC-23, UC-24
 *  - TableUiAdapter event handler                    → UC-19 animation, UC-24 overlay
 *
 * This class stitches them together procedurally for clarity.
 */
public class UC_DealerAndWinConditions_BrianChen {

    private static final Logger LOG = LogManager.getLogger(UC_DealerAndWinConditions_BrianChen.class);

    // ---------------------------------------------------------------
    // UC-19 – Reveal the dealer's hole card
    // ---------------------------------------------------------------

    /**
     * Called by the engine/rules when phase transitions to DEALER_TURN.
     *
     * Collaboration:
     *   GameState.findZone(dealerHandZoneName()) → locates dealer zone
     *   CardInstance.faceUp()                   → currently false for hole card
     *   Rules/engine sets faceUp = true          → via CardOperations.revealCard()
     *   EventBus: "CARD_REVEALED" {instanceId}  → TableUiAdapter drives the flip animation
     *   AnimationController.flip(cardView)       → CSS RotateTransition in JavaFX (UC-19)
     */
    public void revealHoleCard(GameState state, RulesExecutionContext ctx) {
        String dealerZone = state.dealerHandZoneName();
        ZoneState dealerHand = state.findZone(dealerZone)
                .orElseThrow(() -> new IllegalStateException("Dealer zone not found"));

        // UC-19: Find the face-down card (index 1 by convention: dealer's second card is hole).
        List<CardInstance> cards = dealerHand.cards();
        if (cards.size() < 2) return;

        CardInstance holeCard = cards.get(1); // The face-down card
        if (holeCard.faceUp()) return;        // Already revealed (e.g., insurance peek)

        // UC-19: CardOperations.revealCard() sets faceUp = true in the live state.
        ctx.cardOps().revealCard(dealerZone, holeCard.instanceId());

        // UC-19: Publish event; UI's AnimationController.flip() fires the RotateTransition.
        ctx.eventBus().publish(new GameEvent() {
            @Override public String key() { return "CARD_REVEALED"; }
            @Override public Map<String, Object> payload() {
                return Map.of("instanceId", holeCard.instanceId(), "zoneName", dealerZone);
            }
        });
    }

    // ---------------------------------------------------------------
    // UC-21 – Detect Blackjack immediately after initial deal
    // ---------------------------------------------------------------

    /**
     * Called by BlackjackRules.applyAction(DEAL) right after dealing two cards to everyone.
     *
     * Collaboration:
     *   HandState.cards()                    → check for natural (Ace + 10-value)
     *   RulesConfig.parameters()             → "tenValueAttribute" key for deck-agnostic check
     *   HandState.status()                   → set to BLACKJACK if natural
     *   BalanceOperations.adjustBalance()    → immediate 3:2 payout (if dealer has no BJ)
     *   EventBus: "BLACKJACK" {playerId}     → UI renders banner
     *
     * UC-21: If the dealer ALSO has Blackjack, it's a push – handled in resolveRound.
     */
    public void checkForBlackjack(GameState state, RulesExecutionContext ctx) {
        boolean dealerHasBlackjack = isNaturalBlackjack(
                state.findZone(state.dealerHandZoneName()).map(ZoneState::cards).orElse(List.of()),
                ctx.config()
        );

        for (PlayerState player : state.players()) {
            if ("DEALER".equals(player.playerId())) continue;

            for (HandState hand : player.hands()) {
                boolean playerBJ = isNaturalBlackjack(hand.cards(), ctx.config());
                if (!playerBJ) continue;

                if (dealerHasBlackjack) {
                    // Both have Blackjack → push; resolved in resolveRound (UC-23).
                    continue;
                }

                // UC-21: Player natural Blackjack – pay 3:2 immediately, mark hand.
                // HandStatus is set by internal state mutation (engine-owned).
                int payout = (int)(hand.betAmount() * 1.5);
                ctx.balanceOps().adjustBalance(player.playerId(), payout);
                ctx.eventBus().publish(blackjackEvent(player.playerId()));
            }
        }
    }

    /** Deck-agnostic natural Blackjack check using configured attribute keys. */
    private boolean isNaturalBlackjack(List<CardInstance> cards, RulesConfig cfg) {
        if (cards.size() != 2) return false;

        // "blackjackValue" is a derived attribute populated by the schema derivation system
        // (AttributeDerivation in authoring: rank → blackjackValue for standard decks).
        // This stays deck-agnostic because it reads the attribute, not hardcoded rank names.
        String valueAttr = (String) cfg.parameters().getOrDefault("blackjackValueAttribute", "blackjackValue");
        boolean hasAce  = cards.stream().anyMatch(c -> Integer.valueOf(11).equals(c.attributes().get(valueAttr)));
        boolean hasTen  = cards.stream().anyMatch(c -> Integer.valueOf(10).equals(c.attributes().get(valueAttr)));
        return hasAce && hasTen;
    }

    // ---------------------------------------------------------------
    // UC-20 – Dealer draws to 17
    // ---------------------------------------------------------------

    /**
     * Runs inside BlackjackRules.resolveRound() after UC-19 (hole card revealed).
     *
     * Collaboration:
     *   RulesConfig "dealerStandValue" (default 17)
     *   RulesConfig "dealerHitsSoft17" (boolean)
     *   CardOperations.drawTo()        → moves top card from DRAW zone to dealer hand
     *   EventBus "CARD_DEALT"          → UI animates each card with 600ms delay (UC-20)
     *   EventBus "DEALER_BUST"         → all non-bust players win (UC-22)
     */
    public void runDealerDrawLoop(GameState state, RulesExecutionContext ctx) throws RulesExecutionException {
        int standThreshold = (int) ctx.config().parameters().getOrDefault("dealerStandValue", 17);
        boolean hitsSoft17 = (boolean) ctx.config().parameters().getOrDefault("dealerHitsSoft17", false);
        String dealerZone  = state.dealerHandZoneName();
        String drawZone    = "DRAW";

        // Safety cap: prevent infinite loops from misconfigured rules (max 11 cards in BJ).
        int maxDraws = 10;
        int drawn = 0;

        while (drawn < maxDraws) {
            int dealerValue = computeDealerValue(state, dealerZone, ctx.config());
            boolean isSoft  = isSoftTotal(state, dealerZone, ctx.config());

            // UC-20: Stand condition.
            if (dealerValue >= standThreshold && !(hitsSoft17 && isSoft && dealerValue == 17)) break;

            // UC-20: Draw one card face-up.
            ctx.cardOps().drawTo(drawZone, dealerZone, /* faceUp */ true);
            ctx.eventBus().publish(cardDealtEvent(dealerZone));
            drawn++;
        }

        // UC-22: Check dealer bust after draw loop.
        int finalValue = computeDealerValue(state, dealerZone, ctx.config());
        if (finalValue > 21) {
            ctx.eventBus().publish(new GameEvent() {
                @Override public String key() { return "DEALER_BUST"; }
                @Override public Map<String, Object> payload() { return Map.of("dealerValue", finalValue); }
            });
        }
    }

    // ---------------------------------------------------------------
    // UC-22 – Resolve Bust  (per-player, called inside resolveRound)
    // ---------------------------------------------------------------

    /**
     * Determines outcome for each player hand and records it in RoundHistoryEntry.
     *
     * Collaboration:
     *   HandState.status()                 → detect BUST
     *   BalanceOperations.adjustBalance()  → deduct lost bet
     *   EventBus "BUST"                    → bust banner animation in UI
     *   GameState.roundHistory()           → append RoundHistoryEntry for UC-12
     *
     * UC-23 (Push): handled in the same loop when playerValue == dealerValue.
     */
    public void resolveAllOutcomes(GameState state, RulesExecutionContext ctx) throws RulesExecutionException {
        int dealerValue   = computeDealerValue(state, state.dealerHandZoneName(), ctx.config());
        boolean dealerBust = dealerValue > 21;

        for (PlayerState player : state.players()) {
            if ("DEALER".equals(player.playerId())) continue;

            for (HandState hand : player.hands()) {
                OutcomeType outcome = determineOutcome(hand, dealerValue, dealerBust);
                int delta           = computeNetDelta(hand, outcome);

                ctx.balanceOps().adjustBalance(player.playerId(), delta);

                // UC-22 / UC-23: publish outcome event so UI renders Win/Loss/Push/Bust badge.
                ctx.eventBus().publish(outcomeEvent(player.playerId(), hand.handId(), outcome, delta));

                // UC-12 / UC-24: history entry so the History panel (UC-12) and end-of-round
                // summary overlay (UC-24) both have data.
                RoundHistoryEntry entry = makeHistoryEntry(
                        state.roundNumber(), player.playerId(), outcome, hand.betAmount(), delta);
                state.roundHistory().add(entry);
            }
        }

        // UC-24: After all outcomes settled, signal ROUND_ENDED.
        ctx.eventBus().publish(new GameEvent() {
            @Override public String key() { return "ROUND_ENDED"; }
            @Override public Map<String, Object> payload() {
                return Map.of("round", state.roundNumber(), "dealerValue", dealerValue);
            }
        });
    }

    // ---------------------------------------------------------------
    // UC-24 – End-of-Round Summary (UI side)
    // ---------------------------------------------------------------

    /**
     * Handles the "ROUND_ENDED" event on the UI side.
     *
     * Collaboration:
     *   GameState.roundHistory()  → last N entries for the overlay
     *   TableUiAdapter            → shows summary overlay with next-round button
     *
     * The actual JavaFX overlay is built by the rendering layer; this method
     * shows what data it pulls and how it triggers the transition.
     */
    public void onRoundEnded(GameState state, TableUiAdapter ui) {
        // UC-24: Display summary overlay (Win/Loss/Push/Blackjack/Bust per player).
        int round = state.roundNumber();
        List<RoundHistoryEntry> thisRoundEntries = state.roundHistory().stream()
                .filter(e -> e.roundNumber() == round)
                .toList();

        // UI renders a summary; the "Next Round" button calls session.resetRound() (UC-06).
        ui.refreshFromModel(state); // ensures balance labels are current
        // TableUiAdapter shows the overlay; it is dismissed by UC-06's "New Round" button.
        LOG.info("[UI] Round {} summary: {} entries", round, thisRoundEntries.size());
    }

    // ---------------------------------------------------------------
    // Private helpers
    // ---------------------------------------------------------------

    private int computeDealerValue(GameState state, String zoneName, RulesConfig cfg) {
        String valueAttr = (String) cfg.parameters().getOrDefault("blackjackValueAttribute", "blackjackValue");
        return state.findZone(zoneName)
                .map(zone -> zone.cards().stream()
                        .filter(CardInstance::faceUp)
                        .mapToInt(c -> {
                            Object v = c.attributes().get(valueAttr);
                            return v instanceof Integer ? (Integer) v : 0;
                        })
                        .sum())
                .orElse(0);
    }

    private boolean isSoftTotal(GameState state, String zoneName, RulesConfig cfg) {
        // A hand is "soft" if it contains an Ace counted as 11 without busting.
        // Simplified detection: check for any card with blackjackValue == 11.
        return state.findZone(zoneName)
                .map(z -> z.cards().stream()
                        .anyMatch(c -> Integer.valueOf(11).equals(c.attributes().get("blackjackValue"))))
                .orElse(false);
    }

    private OutcomeType determineOutcome(HandState hand, int dealerValue, boolean dealerBust) {
        return switch (hand.status()) {
            case BLACKJACK   -> OutcomeType.BLACKJACK;
            case BUST        -> OutcomeType.BUST;
            case SURRENDERED -> OutcomeType.LOSS;
            default -> {
                int pv = hand.handValue();
                if (dealerBust)         yield OutcomeType.WIN;
                if (pv > dealerValue)   yield OutcomeType.WIN;
                if (pv == dealerValue)  yield OutcomeType.PUSH; // UC-23
                yield OutcomeType.LOSS;
            }
        };
    }

    private int computeNetDelta(HandState hand, OutcomeType outcome) {
        int bet = hand.betAmount();
        return switch (outcome) {
            case BLACKJACK -> (int)(bet * 1.5);
            case WIN       -> bet;
            case PUSH      -> 0;
            case BUST, LOSS -> -bet;
        };
    }

    private GameEvent blackjackEvent(String playerId) {
        return new GameEvent() {
            @Override public String key() { return "BLACKJACK"; }
            @Override public Map<String, Object> payload() { return Map.of("playerId", playerId); }
        };
    }

    private GameEvent cardDealtEvent(String toZone) {
        return new GameEvent() {
            @Override public String key() { return "CARD_DEALT"; }
            @Override public Map<String, Object> payload() { return Map.of("toZone", toZone); }
        };
    }

    private GameEvent outcomeEvent(String pid, String hid, OutcomeType outcome, int delta) {
        return new GameEvent() {
            @Override public String key() { return "OUTCOME_RESOLVED"; }
            @Override public Map<String, Object> payload() {
                return Map.of("playerId", pid, "handId", hid, "outcome", outcome.name(), "delta", delta);
            }
        };
    }

    private RoundHistoryEntry makeHistoryEntry(int round, String pid, OutcomeType outcome, int bet, int delta) {
        return new RoundHistoryEntry() {
            @Override public int roundNumber()  { return round; }
            @Override public String playerId()  { return pid; }
            @Override public OutcomeType outcome() { return outcome; }
            @Override public int betAmount()    { return bet; }
            @Override public int netChipDelta() { return delta; }
        };
    }
}
