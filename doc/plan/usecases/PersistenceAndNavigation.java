package oogasalad.usecases;

// ============================================================
// USE CASE FILE: Game State Persistence & Navigation (Lydia Jung)
// Covers: UC-31 (Save Game), UC-32 (Load a Saved Game),
//         UC-33 (Undo Last Action), UC-34 (Navigate Back to Main Menu),
//         UC-35 (View Game Rules Reference), UC-36 (Track Session Statistics)
//
// APIs used:
//   - oogasalad.api.persistence  (StateSerializer, SerializedState, UndoStack,
//                                  GameStateSnapshot, GameStateRestorationService,
//                                  RulesDocumentProvider,
//                                  SerializationException, NoUndoAvailableException,
//                                  ResourceNotFoundException)
//   - oogasalad.api.engine       (GameSession)
//   - oogasalad.api.model        (GameState, GamePhase, RoundHistoryEntry)
//   - oogasalad.api.plugin       (EventBus, EventSubscription, GameEvent, GamePlugin,
//                                  PluginContext)
// ============================================================

import oogasalad.api.engine.*;
import oogasalad.api.model.*;
import oogasalad.api.persistence.*;
import oogasalad.api.plugin.*;

import java.util.*;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * PersistenceAndNavigationUseCase demonstrates save/load, undo, rules-reference display,
 * and statistics tracking.
 *
 * In the real project:
 *  - UC-31/32  → SaveLoadController (JavaFX, uses FileChooser for paths)
 *  - UC-33     → UndoController (Ctrl+Z handler)
 *  - UC-34     → PauseMenuController
 *  - UC-35     → RulesReferenceController (opens a WebView Stage)
 *  - UC-36     → StatisticsPlugin (installed at session start)
 *
 * The JavaFX FileChooser calls stay in the View layer; this class receives
 * the resolved file path / json string so all APIs remain testable without JavaFX.
 */
public class UC_PersistenceAndNavigation_LydiaJung {

    private static final Logger LOG = LogManager.getLogger(UC_PersistenceAndNavigation_LydiaJung.class);

    // ---------------------------------------------------------------
    // UC-31 – Save game mid-session
    // ---------------------------------------------------------------

    /**
     * Called when the user clicks "Save" from the menu.
     *
     * Collaboration chain:
     *   GameSession.state()              → get the authoritative GameState snapshot
     *   StateSerializer.serialize()      → converts GameState → JSON + schemaVersion
     *   FileWriter (View layer)          → writes json to user-chosen path
     *   EventBus "SAVE_COMPLETED"        → UI shows toast notification
     *
     * @param session     The running game session.
     * @param serializer  Injected StateSerializer implementation.
     * @param eventBus    For posting a confirmation event to the UI.
     * @return            The JSON string written to disk (for testing convenience).
     */
    public String saveGame(
            GameSession session,
            StateSerializer serializer,
            EventBus eventBus
    ) throws SerializationException {

        GameState state = session.state();

        // UC-31: Serialize the full state (players, hands, zones, balances, round number).
        SerializedState serialized = serializer.serialize(state);

        // The View layer (SaveLoadController) calls FileChooser, then writes serialized.json()
        // to disk.  We return the string here so callers can use it directly.
        String json = serialized.json();

        // UC-31: Toast notification via EventBus.
        eventBus.publish(new GameEvent() {
            @Override public String key() { return "SAVE_COMPLETED"; }
            @Override public Map<String, Object> payload() {
                return Map.of("schemaVersion", serialized.schemaVersion(), "byteCount", json.length());
            }
        });

        return json;
    }

    // ---------------------------------------------------------------
    // UC-32 – Load a saved game
    // ---------------------------------------------------------------

    /**
     * Called after the user picks a .json file from FileChooser.
     *
     * Collaboration chain:
     *   FileReader (View layer)          → reads JSON string from disk
     *   SerializedState wrapper          → packages JSON + schema version
     *   StateSerializer.restore()        → reconstructs GameState; validates schema version
     *   GameStateRestorationService      → calls session.replaceState(restoredState)
     *   TableUiAdapter.refreshFromModel() → re-renders all zones and balances
     *
     * @param json          Raw JSON text read from the save file.
     * @param schemaVersion Schema version embedded in the file header.
     * @param session       The running (or freshly created) GameSession to restore into.
     * @param serializer    Injected StateSerializer.
     * @param restoration   Service that wires the restored state back into the engine.
     */
    public void loadGame(
            String json,
            int schemaVersion,
            GameSession session,
            StateSerializer serializer,
            GameStateRestorationService restoration
    ) throws SerializationException {

        // Wrap JSON in SerializedState.
        SerializedState serialized = new SerializedState() {
            @Override public String json()        { return json; }
            @Override public int schemaVersion()  { return schemaVersion; }
        };

        // UC-32: restore() checks schema version; throws SerializationException if incompatible.
        GameState restoredState = serializer.restore(serialized);

        // UC-32: Plug the restored state into the engine so it continues from the saved phase.
        // session.replaceState() is the safe engine hook for this (see game-engine.md).
        restoration.restoreToSession(session, restoredState);

        // The View layer (TableUiAdapter listener) reacts to "STATE_RESTORED" event
        // that GameStateRestorationService emits internally.
    }

    // ---------------------------------------------------------------
    // UC-33 – Undo last action
    // ---------------------------------------------------------------

    /**
     * Called by Ctrl+Z handler or "Undo" button click.
     *
     * Collaboration chain:
     *   UndoStack.canUndo()              → guards the button/shortcut
     *   UndoStack.pop()                  → retrieves previous snapshot
     *   GameStateSnapshot.restoredState() → the pre-action GameState
     *   GameStateRestorationService       → calls session.replaceState()
     *   EventBus "UNDO_APPLIED"          → UI refreshes (same path as load)
     *
     * UC-33 constraints:
     *   - Undo is limited to the CURRENT round (UndoStack is cleared by resetRound()).
     *   - Undo is disabled during DEALER_TURN (checked here before pop()).
     */
    public boolean undoLastAction(
            GameSession session,
            UndoStack undoStack,
            GameStateRestorationService restoration,
            EventBus eventBus
    ) {
        // Prevent undo during dealer turn.
        if (session.phase() == GamePhase.DEALER_TURN) {
            LOG.info("[UNDO] Disabled during dealer turn");
            return false;
        }

        if (!undoStack.canUndo()) {
            LOG.info("[UNDO] Nothing to undo");
            return false;
        }

        try {
            GameStateSnapshot snapshot = undoStack.pop();
            GameState previous = snapshot.restoredState();

            // UC-33: Engine picks up from the restored state's phase.
            restoration.restoreToSession(session, previous);

            // UC-33: Notify UI to re-render zones, balances, hand values.
            eventBus.publish(new GameEvent() {
                @Override public String key() { return "UNDO_APPLIED"; }
                @Override public Map<String, Object> payload() {
                    return Map.of("restoredPhase", previous.phase().name());
                }
            });
            return true;

        } catch (NoUndoAvailableException e) {
            LOG.error("[UNDO] Stack was empty", e);
            return false;
        }
    }

    /**
     * Helper called by the engine/rules layer BEFORE applying each action
     * to push the current state onto the undo stack.
     *
     * Collaboration:
     *   StateSerializer.serialize()  → deep-copy via JSON round-trip
     *   UndoStack.push()             → stores snapshot
     */
    public void pushUndoSnapshot(
            GameState state,
            StateSerializer serializer,
            UndoStack undoStack
    ) throws SerializationException {
        SerializedState snap = serializer.serialize(state);
        GameStateSnapshot snapshot = new GameStateSnapshot() {
            // Restore by deserializing the captured JSON.
            // The real impl might use an in-memory object clone instead for speed.
            @Override public GameState restoredState() {
                try {
                    return serializer.restore(snap);
                } catch (SerializationException e) {
                    throw new RuntimeException("Undo snapshot corrupt", e);
                }
            }
        };
        undoStack.push(snapshot);
    }

    // ---------------------------------------------------------------
    // UC-34 – Navigate back to main menu
    // ---------------------------------------------------------------

    /**
     * "Main Menu" button handler in the pause menu.
     *
     * Collaboration:
     *   Confirmation dialog (View layer) → shown before calling this method
     *   session.resetRound()             → clean up live state (stops dealer loops etc.)
     *   EventBus "NAVIGATE_MAIN_MENU"   → SceneManager switches scene; game objects GC'd
     *
     * UC-34: We do NOT call a "endGame" method on the engine because GameSession
     * is intentionally round-scoped.  The scene switch causes the session to go
     * out of scope and be GC'd naturally.
     */
    public void navigateToMainMenu(GameSession session, EventBus eventBus) {
        // UC-34: resetRound clears any in-flight state (dealer loop, animations).
        session.resetRound();

        // Signal the JavaFX SceneManager to swap the scene.
        eventBus.publish(new GameEvent() {
            @Override public String key() { return "NAVIGATE_MAIN_MENU"; }
            @Override public Map<String, Object> payload() { return Map.of(); }
        });
        // After this point the calling controller holds no further references to `session`,
        // allowing GC to reclaim the game objects (UC-34: "all game objects are dereferenced").
    }

    // ---------------------------------------------------------------
    // UC-35 – View game rules reference
    // ---------------------------------------------------------------

    /**
     * "Rules" button handler.
     *
     * Collaboration:
     *   RulesDocumentProvider.loadRulesMarkdown() → loads rules.md from resources
     *   View layer (WebView / Stage)              → renders Markdown as HTML
     *
     * UC-35: The modal Stage is shown by the View; this method supplies the content.
     * Game state is untouched.
     */
    public String loadRulesDocument(
            String gameId,
            RulesDocumentProvider provider
    ) throws ResourceNotFoundException {
        // UC-35: Returns Markdown text; the caller renders it in a WebView.
        return provider.loadRulesMarkdown(gameId);
    }

    // ---------------------------------------------------------------
    // UC-36 – Track session statistics (StatisticsPlugin)
    // ---------------------------------------------------------------

    /**
     * StatisticsPlugin listens for ROUND_ENDED events and accumulates per-session stats.
     *
     * Collaboration:
     *   GamePlugin.onAttach()             → subscribes to "ROUND_ENDED" on the EventBus
     *   GameEvent.payload()               → carries roundNumber + per-player outcomes
     *   In-memory list                    → appended each round (no persistence until Save)
     *   Stats panel (View)               → reads from this plugin on demand
     */
    static class StatisticsPlugin implements GamePlugin {

        private final List<RoundSummary> history = new ArrayList<>();
        private EventSubscription subscription;

        /** UC-36: Each RoundSummary maps playerId → (outcome, netDelta) for one round. */
        record RoundSummary(int roundNumber, String playerId, String outcome, int netDelta) {}

        @Override
        public void onAttach(PluginContext context) {
            EventBus bus = context.eventBus();

            // UC-36: Subscribe once; keep the subscription handle for cleanup on scene exit.
            subscription = bus.subscribe("ROUND_ENDED", event -> {
                Map<String, Object> payload = event.payload();
                int round = (int) payload.get("round");

                // UC-36: The engine also publishes per-player OUTCOME_RESOLVED events;
                // accumulate them in a session-level list. Simplified: store round number only.
                history.add(new RoundSummary(round,
                        (String) payload.getOrDefault("playerId", "UNKNOWN"),
                        (String) payload.getOrDefault("outcome", "?"),
                        (int)    payload.getOrDefault("netDelta", 0)));
            });
        }

        /** UC-36: Called by the "Stats" panel controller to render the table. */
        public List<RoundSummary> getHistory() {
            return Collections.unmodifiableList(history);
        }

        /** UC-36: Win rate = rounds won / total rounds. */
        public double winRate() {
            if (history.isEmpty()) return 0.0;
            long wins = history.stream().filter(s -> "WIN".equals(s.outcome()) || "BLACKJACK".equals(s.outcome())).count();
            return (double) wins / history.size();
        }

        /** UC-36: Net chip change over the full session. */
        public int sessionNetDelta() {
            return history.stream().mapToInt(RoundSummary::netDelta).sum();
        }

        /** Unsubscribe when the scene is torn down to avoid memory leaks. */
        public void detach() {
            if (subscription != null) subscription.unsubscribe();
        }
    }
}
