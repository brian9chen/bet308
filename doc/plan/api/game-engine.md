# Game Engine

## Overview
This API is the game runner. It owns the current `GameState` and is the main place where actions go.

High-level responsibilities:
- start/reset a session
- enforce turn order
- call rules to validate/apply actions
- emit events so the UI can update

The engine should not use JavaFX and should be reusable across games.

## Classes
```java
package oogasalad.api.engine;

import oogasalad.api.model.GameAction;
import oogasalad.api.model.GamePhase;
import oogasalad.api.model.GameState;
import oogasalad.api.rules.GameRules;
import oogasalad.api.plugin.EventBus;
import java.util.List;
import java.util.Optional;

/**
 * Configures generic engine behavior that is stable across multiple games.
 * Game-specific decisions remain in the `GameRules` implementation.
 */
interface EngineConfig {
    /** Default number of human players allowed for this run (authoring/UI may still override). */
    int maxHumanPlayers();

    /** Randomness source abstraction for deterministic testing. */
    RandomSource randomSource();
}

/**
 * Abstract random source to enable deterministic tests and reproducible sessions.
 */
interface RandomSource {
    int nextInt(int bound);
    double nextDouble();
}

/**
 * Input required to set up a session.
 *
 * The engine may add a dealer player automatically if the game requires it
 * (from a dealer strategy hook or game rules metadata).
 */
interface GameSessionSetup {
    List<PlayerSeat> humanSeats();
    Optional<DealerSpec> dealerSpec();
    GamePhase initialPhase();
}

/**
 * Human seat metadata provided by the player/UI layer.
 */
interface PlayerSeat {
    String playerId();
    String displayName();
    int startingBalance();
}

/**
 * How a dealer is created and/or behaves.
 * The AI strategy details are intentionally not embedded in the engine.
 */
interface DealerSpec {
    /** Dealer player id (engine will place it at the correct index for turn ordering). */
    String dealerId();
    /** Which strategy or behavior drives dealer actions. */
    String strategyId();
}

/**
 * Main entry point to run a game.
 *
 * It owns the authoritative `GameState` and coordinates rule validation/application.
 */
interface GameEngine {
    /**
     * Create and start a session.
     * - builds fresh state
     * - calls rules setup hooks (deck)
     * - transitions to the first playable phase
     */
    GameSession startSession(GameRules rules, GameSessionSetup setup, EngineConfig config, EventBus eventBus);
}

/**
 * Represents a single running session.
 */
interface GameSession {
    /** Current authoritative state snapshot reference (engine controls mutation). */
    GameState state();

    /** Current phase driven by the engine. */
    GamePhase phase();

    /** Start a new round without restarting the JVM. */
    void resetRound();

    /**
     * Primary entry point: process an action request.
     *
     * Generic engine behavior (turn order gating, phase gating, invalid-action emission):
     * - Rejects out-of-turn actions without invoking rules.
     * - Delegates validation and application to `GameRules`.
     * - Emits events for UI update and plugin listeners.
     */
    ActionProcessingResult processAction(GameAction action);

    /**
     * Replace the authoritative state reference.
     *
     * This is required for load/undo, where persistence restores a previously
     * serialized/snapshotted `GameState` and the engine continues from that exact phase.
     */
    void replaceState(GameState restoredState);
}

/**
 * Result returned to the caller to guide UI responsiveness.
 * Detailed outcomes (bet resolved, winner decided, etc.) are broadcast as events.
 */
interface ActionProcessingResult {
    /** True if the engine accepted the action for processing (even if rules later reject). */
    boolean accepted();
    /** Optional message for UI toast when accepted==true but rules rejected. */
    Optional<String> errorMessage();
}

/**
 * Optional policy extension point: controls how the engine validates action turn ownership.
 */
```

## Details
Examples:
- If the wrong player tries to act, `processAction` rejects it (and the UI can show a message/log it).
- `resetRound()` clears hands/zones but keeps the session running.

## Considerations
Undo/load works by restoring a `GameState` and calling `replaceState()`. Persisted snapshots loaded from disk are **JSON** (see **Persistence** API and `doc/SCOPE_PLANNING.md`).
