package oogasalad.usecases;

// ============================================================
// USE CASE FILE: Multiplayer & Player Management (Allen Yao)
// Covers: UC-43 (Add a Human Player), UC-44 (Remove a Player Between Rounds),
//         UC-45 (Add an AI Player), UC-46 (AI Player Takes Turn Automatically),
//         UC-47 (Display All Players' Scores), UC-48 (Enforce Turn Order)
//
// APIs used:
//   - oogasalad.api.engine  (GameSession, GameSessionSetup, PlayerSeat, DealerSpec,
//                             ActionProcessingResult)
//   - oogasalad.api.model   (GameState, PlayerState, HandState, GameAction, ActionType,
//                             ActionPayload, GamePhase)
//   - oogasalad.api.plugin  (EventBus, GameEvent, GamePlugin, PluginContext)
//   - oogasalad.api.rules   (GameRules, ValidationResult)
// ============================================================

import oogasalad.api.engine.*;
import oogasalad.api.model.*;
import oogasalad.api.plugin.*;
import oogasalad.api.rules.*;

import java.util.*;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * MultiplayerManagementUseCase demonstrates how players (human and AI) are
 * added, removed, and managed within a running session, and how turn order
 * is enforced by the engine.
 */
public class UC_MultiplayerManagement_AllenYao {

    private static final Logger LOG = LogManager.getLogger(UC_MultiplayerManagement_AllenYao.class);

    // ---------------------------------------------------------------
    // UC-43 – Add a Human Player (lobby screen)
    // ---------------------------------------------------------------

    /**
     * Called when the user clicks "Add Player" in the lobby and submits a name.
     *
     * Collaboration:
     *   Input validation (this method)       → name non-empty and unique
     *   PlayerSeat                           → lightweight data object for the engine
     *   GameSessionSetup                     → rebuilt with updated seat list
     *   GameEngine.startSession()            → called AFTER all lobby changes are confirmed
     *   EventBus "PLAYER_ADDED"              → lobby UI redraws seat widgets
     *
     * UC-43: Validation happens before touching the engine, so the engine always
     * receives a valid seat list.
     */
    public PlayerSeat addHumanPlayer(
            String displayName,
            int startingBalance,
            List<PlayerSeat> existingSeats,
            EventBus eventBus
    ) throws IllegalArgumentException {

        // UC-43: Non-empty name check.
        if (displayName == null || displayName.isBlank())
            throw new IllegalArgumentException("Player name must not be empty");

        // UC-43: Unique name check.
        boolean duplicate = existingSeats.stream()
                .anyMatch(s -> s.displayName().equalsIgnoreCase(displayName.trim()));
        if (duplicate)
            throw new IllegalArgumentException("Name already taken: " + displayName);

        // UC-43: Positive balance.
        if (startingBalance <= 0)
            throw new IllegalArgumentException("Starting balance must be positive");

        String playerId = "P" + (existingSeats.size() + 1);
        PlayerSeat seat = new PlayerSeat() {
            @Override public String playerId()      { return playerId; }
            @Override public String displayName()   { return displayName.trim(); }
            @Override public int startingBalance()  { return startingBalance; }
        };

        // UC-43: Notify lobby UI to add a seat widget for this player.
        eventBus.publish(new GameEvent() {
            @Override public String key() { return "PLAYER_ADDED"; }
            @Override public Map<String, Object> payload() {
                return Map.of("playerId", playerId, "displayName", displayName.trim(), "balance", startingBalance);
            }
        });

        return seat;
    }

    // ---------------------------------------------------------------
    // UC-44 – Remove a Player Between Rounds
    // ---------------------------------------------------------------

    /**
     * Called when a player clicks "Leave Table" between rounds.
     *
     * Collaboration:
     *   GameState.findPlayer()       → confirm player exists
     *   StatisticsPlugin             → record final chip count before removal
     *   EventBus "PLAYER_REMOVED"   → UI removes seat widget and reflows remaining zones
     *
     * UC-44: Player removal is ONLY allowed between rounds (BETTING phase).
     *         The engine does not expose a removePlayer() method directly; removal
     *         is done by rebuilding the session with an updated seat list on the next
     *         call to engine.startSession().  For the current round, we flag the player
     *         as "leaving" so the engine skips them.
     *
     * Note: In a fuller implementation the engine would expose an explicit
     * removePlayerSeat() mutator; this shows the intent using available APIs.
     */
    public void removePlayer(
            String playerId,
            GameSession session,
            EventBus eventBus
    ) throws IllegalStateException {

        // UC-44: Only allowed between rounds.
        if (session.phase() != GamePhase.BETTING)
            throw new IllegalStateException("Cannot remove a player during an active round");

        GameState state = session.state();
        PlayerState player = state.findPlayer(playerId)
                .orElseThrow(() -> new NoSuchElementException("Player not found: " + playerId));

        int finalBalance = player.balance();

        // UC-44: StatisticsPlugin listens for "PLAYER_REMOVED" and logs the final chip count.
        eventBus.publish(new GameEvent() {
            @Override public String key() { return "PLAYER_REMOVED"; }
            @Override public Map<String, Object> payload() {
                return Map.of("playerId", playerId,
                              "displayName", player.displayName(),
                              "finalBalance", finalBalance);
            }
        });
        // Caller rebuilds session setup (minus this seat) and calls engine.startSession()
        // at the start of the next round.
    }

    // ---------------------------------------------------------------
    // UC-45 – Add an AI Player
    // ---------------------------------------------------------------

    /**
     * Called when the user clicks "Add Bot" and selects a difficulty.
     *
     * Collaboration:
     *   DealerSpec.strategyId()     → maps to a registered AI strategy ("BASIC" / "OPTIMAL")
     *   PlayerSeat                  → same data object as human players (engine is agnostic)
     *   EventBus "AI_PLAYER_ADDED"  → lobby UI renders an AI badge on the seat widget
     *
     * UC-45: The engine treats AI seats identically to human seats; the only difference
     * is that their turns are handled by an AIPlayerPlugin (UC-46) rather than waiting
     * for a button click.
     */
    public DealerSpec addAiPlayer(String difficulty, EventBus eventBus) {
        // "BASIC" → always hits below 17 (loaded from strategy.json)
        // "OPTIMAL" → basic-strategy table lookup
        String strategyId = switch (difficulty.toUpperCase()) {
            case "BASIC"   -> "BLACKJACK_BASIC_STRATEGY";
            case "OPTIMAL" -> "BLACKJACK_OPTIMAL_STRATEGY";
            default        -> throw new IllegalArgumentException("Unknown difficulty: " + difficulty);
        };

        DealerSpec spec = new DealerSpec() {
            @Override public String dealerId()    { return "AI_" + difficulty.toUpperCase(); }
            @Override public String strategyId() { return strategyId; }
        };

        eventBus.publish(new GameEvent() {
            @Override public String key() { return "AI_PLAYER_ADDED"; }
            @Override public Map<String, Object> payload() {
                return Map.of("dealerId", spec.dealerId(), "strategyId", strategyId);
            }
        });

        return spec;
    }

    // ---------------------------------------------------------------
    // UC-46 – AI Player Takes Turn Automatically
    // ---------------------------------------------------------------

    /**
     * AIPlayerPlugin subscribes to TURN_CHANGED and fires the AI's chosen action
     * after a simulated thinking delay.
     *
     * Collaboration:
     *   EventBus "TURN_CHANGED"          → triggers the plugin
     *   GameState.activePlayerId()       → check if it's the AI's turn
     *   AIStrategy.chooseAction()        → computes the best action (no UI input needed)
     *   GameSession.processAction()      → submits action; engine enforces rules
     *   EventBus "AI_THINKING"           → UI shows spinner on AI zone during delay
     *
     * UC-46: 1-second simulated delay uses a JavaFX PauseTransition in the real impl;
     *         shown here as Thread.sleep() for clarity.
     */
    static class AIPlayerPlugin implements GamePlugin {

        private final String aiPlayerId;
        private final AIStrategy strategy;

        AIPlayerPlugin(String aiPlayerId, AIStrategy strategy) {
            this.aiPlayerId = aiPlayerId;
            this.strategy   = strategy;
        }

        @Override
        public void onAttach(PluginContext context) {
            GameSession session = context.session();
            EventBus bus        = context.eventBus();

            bus.subscribe("TURN_CHANGED", event -> {
                String activePlayer = (String) event.payload().getOrDefault("activePlayerId", "");
                if (!aiPlayerId.equals(activePlayer)) return; // not this AI's turn

                // UC-46: Show "thinking" spinner.
                bus.publish(new GameEvent() {
                    @Override public String key() { return "AI_THINKING"; }
                    @Override public Map<String, Object> payload() { return Map.of("playerId", aiPlayerId); }
                });

                // UC-46: Simulate 1-second delay (real impl: PauseTransition).
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    LOG.warn("[AI] Thinking delay interrupted", e);
                }

                // UC-46: Strategy reads state and picks an action.
                GameAction aiAction = strategy.chooseAction(aiPlayerId, session.state());
                ActionProcessingResult result = session.processAction(aiAction);

                if (!result.accepted()) {
                    result.errorMessage().ifPresent(msg ->
                        LOG.warn("[AI] Action rejected: {}", msg));
                }
            });
        }
    }

    /** Minimal AI strategy interface (not part of the public API spec but needed here). */
    interface AIStrategy {
        GameAction chooseAction(String playerId, GameState state);
    }

    /** Example basic strategy: always hit below 17, stand at 17+. */
    static class BasicAIStrategy implements AIStrategy {
        @Override
        public GameAction chooseAction(String playerId, GameState state) {
            PlayerState player = state.findPlayer(playerId).orElseThrow();
            int handValue = player.hands().stream()
                    .findFirst()
                    .map(HandState::handValue)
                    .orElse(0);

            ActionType chosen = (handValue < 17) ? ActionType.HIT : ActionType.STAND;

            return new GameAction() {
                @Override public String playerId()       { return playerId; }
                @Override public ActionType type()       { return chosen; }
                @Override public ActionPayload payload() { return emptyPayload(); }
            };
        }
    }

    // ---------------------------------------------------------------
    // UC-47 – Display All Players' Scores (tooltip / HUD panel)
    // ---------------------------------------------------------------

    /**
     * Called when the user hovers over a player's hand zone.
     *
     * Collaboration:
     *   GameState.findPlayer()       → player's current state
     *   PlayerState.hands()          → hand value and bet
     *   PlayerState.balance()        → current chip count
     *   GameState.roundHistory()     → session win/loss record
     *
     * Returns a plain data record; the JavaFX tooltip controller renders it.
     * No engine or rules calls are needed – UC-47 is purely a read from GameState.
     */
    public PlayerScoreInfo getPlayerScoreInfo(String playerId, GameState state) {
        PlayerState player = state.findPlayer(playerId)
                .orElseThrow(() -> new NoSuchElementException("Player not found: " + playerId));

        int handValue = player.hands().stream()
                .findFirst()
                .map(HandState::handValue)
                .orElse(0);

        int betAmount = player.hands().stream()
                .findFirst()
                .map(HandState::betAmount)
                .orElse(0);

        // UC-47: Win/loss record from session history (populated by resolveRound).
        long wins   = state.roundHistory().stream()
                .filter(e -> e.playerId().equals(playerId) &&
                             (e.outcome() == OutcomeType.WIN || e.outcome() == OutcomeType.BLACKJACK))
                .count();
        long losses = state.roundHistory().stream()
                .filter(e -> e.playerId().equals(playerId) &&
                             (e.outcome() == OutcomeType.LOSS || e.outcome() == OutcomeType.BUST))
                .count();

        return new PlayerScoreInfo(
                player.displayName(), handValue, betAmount, player.balance(), wins, losses);
    }

    /** Data record rendered by the JavaFX tooltip. */
    record PlayerScoreInfo(
            String displayName,
            int handValue,
            int betAmount,
            int balance,
            long sessionWins,
            long sessionLosses
    ) {}

    // ---------------------------------------------------------------
    // UC-48 – Enforce Turn Order
    // ---------------------------------------------------------------

    /**
     * Demonstrates how the engine enforces turn order.
     * This logic lives inside GameSession.processAction().
     *
     * Collaboration:
     *   GameState.activePlayerId()    → the only player allowed to act right now
     *   GameAction.playerId()         → who is attempting to act
     *   GameSession.processAction()   → rejects out-of-turn actions before calling rules
     *   EventBus "INVALID_ACTION"     → logged for UI (action buttons are disabled for
     *                                   non-active players, so this is a safety net)
     *
     * UC-48: The UI also disables buttons for non-active players, but the engine is the
     * authoritative gatekeeper – buttons and keyboard shortcuts cannot bypass it.
     */
    public static ActionProcessingResult enforcesTurnOrder(
            GameAction action,
            GameSession session,
            EventBus eventBus
    ) {
        String activePlayerId = session.state().activePlayerId().orElse(null);

        if (activePlayerId == null || !activePlayerId.equals(action.playerId())) {
            // UC-48: Reject without calling rules.validateAction().
            eventBus.publish(new GameEvent() {
                @Override public String key() { return "INVALID_ACTION"; }
                @Override public Map<String, Object> payload() {
                    return Map.of(
                        "attemptedBy", action.playerId(),
                        "activePlayer", String.valueOf(activePlayerId),
                        "reason", "OUT_OF_TURN"
                    );
                }
            });

            return new ActionProcessingResult() {
                @Override public boolean accepted() { return false; }
                @Override public Optional<String> errorMessage() {
                    return Optional.of("It is not your turn.");
                }
            };
        }

        // If turn is valid, delegate to the real GameSession.processAction().
        return session.processAction(action);
    }

    // ---------------------------------------------------------------
    // Private helpers
    // ---------------------------------------------------------------

    private static ActionPayload emptyPayload() {
        return new ActionPayload() {
            @Override public Optional<Integer> betAmount()       { return Optional.empty(); }
            @Override public Optional<Integer> sideBetAmount()   { return Optional.empty(); }
            @Override public Optional<String>  targetHandId()    { return Optional.empty(); }
            @Override public Map<String, Object> rawAttributes() { return Map.of(); }
        };
    }
}
